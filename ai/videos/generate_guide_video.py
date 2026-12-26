"""Narrate bundled public guides with 3-scene illustrations and WebVTT subtitles. No patient input is accepted."""
import argparse
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time

from PIL import Image, ImageDraw, ImageFont, ImageOps

HERE = Path(__file__).resolve().parent
MAIN = HERE.parents[1] / "app/app/src/main"
ILLUSTRATIONS_DIR = HERE / "illustrations"
VOICE = "pt-PT-RaquelNeural"
RATE = "-15%"
WIDTH, HEIGHT = 960, 540
VIDEO_WIDTH, VIDEO_HEIGHT = 854, 480
KB_WIDTH, KB_HEIGHT = 1708, 960
FPS = 12
KB_FPS = 20
FADE_SECONDS = 0.6
MAX_VIDEO_BYTES = 2_306_867  # 2.2 MiB budget per moving guide
INK, PAPER, BLUE, TEAL = "#142D47", "#FAF7EF", "#07568D", "#00786B"
IMAGE_EXTS = (".jpeg", ".jpg", ".png", ".webp")
VIDEO_EXTS = (".mp4", ".mov", ".webm")
XFADE_TRANSITIONS = ("fade", "smoothleft", "fade", "smoothright", "fade")


def font(name, size):
    return ImageFont.truetype(str(MAIN / f"res/font/atkinson_{name}.ttf"), size)


def safe_raw_name(module_id):
    return "guia_" + module_id.replace("-", "_")


def wrap(text, face, width):
    lines = []
    for word in text.split():
        if face.getlength(word) > width:
            raise ValueError(f"Palavra demasiado larga: {word}")
        if lines and face.getlength(lines[-1] + " " + word) <= width:
            lines[-1] += " " + word
        else:
            lines.append(word)
    return lines


def scene_index_for_section(section_index, total_sections):
    """Map intro + first section -> scene 0, middle sections -> scene 1, final takeaway -> scene 2."""
    if total_sections <= 1 or section_index <= 0:
        return 0
    if section_index >= total_sections - 1:
        return 2
    return 1


def sentence_cues_with_scene(guide):
    """Yield (scene_idx, title, [sentence]) for illustrated videos so Compose wraps subtitles cleanly at any text scale."""
    for _, scene_idx, title, lines in sentence_cues_with_segment(guide):
        yield scene_idx, title, lines


def segment_descriptors(guide):
    """Return ordered visual shot metadata: intro followed by each section."""
    sections = guide["seccoes"]
    total = len(sections)
    segments = [{
        "kind": "intro",
        "scene_idx": 0,
        "badge": "VendanzaCare",
        "title": guide["titulo"],
        "subtitle": guide["resumo"],
    }]
    for idx, section in enumerate(sections):
        segments.append({
            "kind": "section",
            "scene_idx": scene_index_for_section(idx, total),
            "badge": f"{idx + 1}/{total}",
            "title": section["titulo"],
            "subtitle": "",
        })
    return segments


def sentence_cues_with_segment(guide):
    """Yield (segment_idx, scene_idx, title, [sentence]) aligned 1-to-1 with WebVTT cues."""
    sections = guide["seccoes"]
    total = len(sections)
    groups = [(0, 0, guide["titulo"], [guide["resumo"]])]
    for idx, section in enumerate(sections):
        groups.append((
            idx + 1,
            scene_index_for_section(idx, total),
            section["titulo"],
            [section["texto"], *section.get("pontos", [])],
        ))
    for seg_idx, scene_idx, title, paragraphs in groups:
        for paragraph in paragraphs:
            for sentence in re.split(r"(?<=[.!?])\s+", paragraph.strip()):
                sentence = sentence.strip()
                if sentence:
                    yield seg_idx, scene_idx, title, [sentence]


def slides(guide):
    groups = [(guide["titulo"], [guide["resumo"]])]
    for section in guide["seccoes"]:
        groups.append((section["titulo"], [section["texto"], *section.get("pontos", [])]))
    face = font("regular", 48)
    for title, paragraphs in groups:
        for paragraph in paragraphs:
            for sentence in re.split(r"(?<=[.!?])\s+", paragraph.strip()):
                if not sentence:
                    continue
                lines = wrap(sentence, face, WIDTH - 96)
                for i in range(0, len(lines), 3):
                    yield title, lines[i:i + 3]


def find_scenes(module_id, illustration=None, illustrations_dir=ILLUSTRATIONS_DIR):
    """Auto-detect 1..3 scene assets (video clips or images) for a guide."""
    if illustration is not None:
        if isinstance(illustration, (list, tuple)):
            return [Path(p) for p in illustration if Path(p).is_file()]
        single = Path(illustration)
        return [single] if single.is_file() else []

    if not illustrations_dir.is_dir():
        return []

    numbered = []
    for idx in (1, 2, 3):
        found = None
        for ext in (*VIDEO_EXTS, *IMAGE_EXTS):
            candidate = illustrations_dir / f"{module_id}_{idx}{ext}"
            if candidate.is_file():
                found = candidate
                break
        if found is not None:
            numbered.append(found)
    if numbered:
        return numbered

    for ext in (*VIDEO_EXTS, *IMAGE_EXTS):
        candidate = illustrations_dir / f"{module_id}{ext}"
        if candidate.is_file():
            return [candidate]
    return []


def paint(path, title, lines):
    image = Image.new("RGB", (WIDTH, HEIGHT), PAPER)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, WIDTH, 10), fill=BLUE)
    draw.text((48, 30), "VendanzaCare", font=font("bold", 30), fill=BLUE)
    heading = font("bold", 38)
    for i, line in enumerate(wrap(title, heading, WIDTH - 96)):
        if i >= 3:
            raise ValueError("Título demasiado longo.")
        draw.text((48, 84 + 46 * i), line, font=heading, fill=INK)
    draw.rectangle((0, 260, WIDTH, HEIGHT), fill=INK)
    for i, line in enumerate(lines):
        draw.text((48, 295 + 68 * i), line, fill="white", font=font("regular", 48))
    image.save(path)


def prepare_image(source, destination, size):
    with Image.open(source) as img:
        fitted = ImageOps.fit(img.convert("RGB"), size, method=Image.Resampling.LANCZOS)
        fitted.save(destination, format="JPEG", quality=92)


def run(*args, cwd=None):
    return subprocess.run(args, cwd=cwd, check=True, text=True, capture_output=False)


def duration(path):
    value = subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration",
                                     "-of", "default=nw=1:nk=1", str(path)], text=True)
    return round(float(value) * 1000)


def clock(ms, separator):
    sec, fraction = divmod(ms, 1000)
    minutes, sec = divmod(sec, 60)
    hours, minutes = divmod(minutes, 60)
    return f"{hours:02}:{minutes:02}:{sec:02}{separator}{fraction:03}"


def captions(cues, fmt):
    sep = "." if fmt == "vtt" else ","
    text = "WEBVTT\n\n" if fmt == "vtt" else ""
    for i, (start, end, lines) in enumerate(cues, 1):
        text += f"{i}\n{clock(start, sep)} --> {clock(end, sep)}\n" + "\n".join(lines) + "\n\n"
    return text


def narrate(text, path):
    import edge_tts
    last_error = None
    for attempt in range(5):
        try:
            edge_tts.Communicate(text, VOICE, rate=RATE).save_sync(str(path))
            time.sleep(0.25)
            return
        except Exception as exc:
            last_error = exc
            time.sleep(1.5 * (attempt + 1))
    raise last_error


def paint_intro_banner(path, badge, title, subtitle, max_width=806):
    """Render a crisp translucent intro lower-third card with VendanzaCare branding."""
    badge_font = font("bold", 15)
    title_font = font("bold", 27)
    sub_font = font("regular", 17)
    inner_w = max_width - 52
    title_lines = wrap(title, title_font, inner_w)[:2]
    sub_lines = wrap(subtitle, sub_font, inner_w)[:1] if subtitle else []

    badge_w = int(badge_font.getlength(badge.upper())) + 20
    text_w = max(
        [badge_w]
        + [int(title_font.getlength(line)) for line in title_lines]
        + [int(sub_font.getlength(line)) for line in sub_lines]
    )
    width = min(max_width, max(320, text_w + 62))
    height = 24 + 26 + len(title_lines) * 34 + (24 if sub_lines else 0) + 16

    img = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    draw.rounded_rectangle((0, 0, width - 1, height - 1), radius=14, fill=(20, 45, 71, 226), outline=(255, 255, 255, 55), width=1)
    draw.rounded_rectangle((12, 14, 18, height - 15), radius=3, fill=(0, 120, 107, 255))
    draw.rounded_rectangle((28, 14, 28 + badge_w, 38), radius=6, fill=(0, 120, 107, 255))
    draw.text((38, 17), badge.upper(), font=badge_font, fill=(255, 255, 255, 255))

    y = 46
    for line in title_lines:
        draw.text((28, y), line, font=title_font, fill=(255, 255, 255, 255))
        y += 34
    if sub_lines:
        draw.text((28, y + 2), sub_lines[0], font=sub_font, fill=(224, 236, 245, 255))
    img.save(path, format="PNG")


def paint_chapter_pill(path, badge, title, max_width=806):
    """Render a compact top-left animated chapter pill that stays clear of illustration focal subjects."""
    badge_font = font("bold", 17)
    title_font = font("bold", 20)
    badge_w = max(44, int(badge_font.getlength(badge)) + 20)
    avail_w = max_width - badge_w - 44
    label = title
    while title_font.getlength(label) > avail_w and len(label) > 8:
        label = label[:-2].rstrip() + "…"
    title_w = int(title_font.getlength(label))
    width = min(max_width, badge_w + title_w + 42)
    height = 48

    img = Image.new("RGBA", (width, height), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    draw.rounded_rectangle((0, 0, width - 1, height - 1), radius=24, fill=(20, 45, 71, 222), outline=(255, 255, 255, 55), width=1)
    draw.rounded_rectangle((6, 6, 6 + badge_w, height - 7), radius=18, fill=(0, 120, 107, 255))
    bx = 6 + (badge_w - int(badge_font.getlength(badge))) // 2
    draw.text((bx, 13), badge, font=badge_font, fill=(255, 255, 255, 255))
    draw.text((badge_w + 20, 11), label, font=title_font, fill=(255, 255, 255, 255))
    img.save(path, format="PNG")


def _camera_motion_expr(shot_idx, denom):
    """Six distinct, clearly perceptible smooth zoom/pan camera moves across 1708x960 source frames."""
    preset = shot_idx % 6
    if preset == 0:
        return f"z='1.00+0.18*on/{denom}':x='(iw-iw/zoom)*0.50':y='(ih-ih/zoom)*0.42'"
    if preset == 1:
        return f"z='1.22':x='(iw-iw/zoom)*(0.12+0.76*on/{denom})':y='(ih-ih/zoom)*0.46'"
    if preset == 2:
        return f"z='1.24-0.20*on/{denom}':x='(iw-iw/zoom)*0.50':y='(ih-ih/zoom)*0.44'"
    if preset == 3:
        return f"z='1.14+0.10*on/{denom}':x='(iw-iw/zoom)*(0.86-0.72*on/{denom})':y='(ih-ih/zoom)*0.46'"
    if preset == 4:
        return f"z='1.18+0.06*on/{denom}':x='(iw-iw/zoom)*(0.20+0.60*on/{denom})':y='(ih-ih/zoom)*(0.34+0.26*on/{denom})'"
    return f"z='1.22-0.22*on/{denom}':x='(iw-iw/zoom)*0.50':y='(ih-ih/zoom)*0.48'"


def _encode_storyboard(folder, shots, audio_source, out_mp4, mode, crf, copy_audio=False):
    """Render dynamic multi-shot 16:9 scenes with camera motion, animated chapter pills and transitions."""
    active = [shot for shot in shots if shot["ms"] > 0]
    if not active:
        raise ValueError("Nenhuma cena ativa para renderizar.")

    shot_secs = [shot["ms"] / 1000.0 for shot in active]
    fade_s = min(FADE_SECONDS, min(shot_secs) * 0.35) if len(active) > 1 else 0.0
    out_fps = KB_FPS if mode == "kenburns" else FPS
    out_w, out_h = (VIDEO_WIDTH, VIDEO_HEIGHT) if mode == "kenburns" else (WIDTH, HEIGHT)

    cmd = ["ffmpeg", "-y", "-loglevel", "error"]
    filters = []
    next_input = 0
    prepared_cache = {}

    for idx, (shot, dur_s) in enumerate(zip(active, shot_secs)):
        asset = shot["asset"]
        pad_s = fade_s if idx < len(active) - 1 else 0.0
        clip_s = dur_s + pad_s
        is_video = asset.suffix.lower() in VIDEO_EXTS
        base_in = next_input
        next_input += 1

        if is_video:
            # Strip any embedded audio from AI-animated scene clips; narration provides audio.
            cmd += ["-stream_loop", "-1", "-an", "-i", str(asset)]
            filters.append(
                f"[{base_in}:v]trim=duration={clip_s:.3f},setpts=PTS-STARTPTS,fps={out_fps},"
                f"scale={out_w}:{out_h}:force_original_aspect_ratio=increase,"
                f"crop={out_w}:{out_h},setsar=1,format=yuv420p[b{idx}]"
            )
        elif mode == "kenburns":
            cache_key = ("kb", str(asset))
            prep = prepared_cache.get(cache_key)
            if prep is None:
                prep = folder / f"scene-kb-{len(prepared_cache)}.jpg"
                prepare_image(asset, prep, (KB_WIDTH, KB_HEIGHT))
                prepared_cache[cache_key] = prep
            frames = max(2, round(clip_s * out_fps))
            denom = max(1, frames - 1)
            zp = _camera_motion_expr(idx, denom)
            cmd += ["-i", str(prep)]
            filters.append(
                f"[{base_in}:v]zoompan={zp}:d={frames}:s={out_w}x{out_h}:fps={out_fps},"
                f"setpts=PTS-STARTPTS,setsar=1,format=yuv420p[b{idx}]"
            )
        else:
            cache_key = ("still", str(asset))
            prep = prepared_cache.get(cache_key)
            if prep is None:
                prep = folder / f"scene-still-{len(prepared_cache)}.jpg"
                prepare_image(asset, prep, (out_w, out_h))
                prepared_cache[cache_key] = prep
            cmd += ["-loop", "1", "-framerate", str(out_fps), "-t", f"{clip_s:.3f}", "-i", str(prep)]
            filters.append(f"[{base_in}:v]setpts=PTS-STARTPTS,setsar=1,format=yuv420p[b{idx}]")

        title = shot.get("title", "").strip()
        if mode == "kenburns" and title and dur_s >= 2.2:
            banner_path = folder / f"banner-{idx}.png"
            if shot.get("kind") == "intro":
                paint_intro_banner(banner_path, shot.get("badge", "VendanzaCare"), title, shot.get("subtitle", ""), max_width=out_w - 48)
                overlay_pos = "x='24':y='H-h-20+18*pow(1-min(t/0.45,1),3)'"
            else:
                paint_chapter_pill(banner_path, shot.get("badge", ""), title, max_width=out_w - 40)
                overlay_pos = "x='20-26*pow(1-min(t/0.45,1),3)':y='18'"
            banner_dur = min(4.2, max(2.0, dur_s - 0.35))
            fade_out_start = max(0.5, banner_dur - 0.45)
            ov_in = next_input
            next_input += 1
            cmd += ["-loop", "1", "-framerate", str(out_fps), "-t", f"{banner_dur:.3f}", "-i", str(banner_path)]
            filters.append(
                f"[{ov_in}:v]format=rgba,fade=t=in:st=0.05:d=0.35:alpha=1,"
                f"fade=t=out:st={fade_out_start:.3f}:d=0.40:alpha=1[ov{idx}]"
            )
            filters.append(
                f"[b{idx}][ov{idx}]overlay={overlay_pos}:eof_action=pass:format=auto,format=yuv420p[s{idx}]"
            )
        else:
            filters.append(f"[b{idx}]null[s{idx}]")

    if len(active) == 1:
        filters.append("[s0]null[vout]")
    else:
        prev = "s0"
        offset = 0.0
        for idx in range(1, len(active)):
            offset += shot_secs[idx - 1]
            out_label = "vout" if idx == len(active) - 1 else f"v0{idx}"
            transition = XFADE_TRANSITIONS[(idx - 1) % len(XFADE_TRANSITIONS)] if mode == "kenburns" else "fade"
            filters.append(
                f"[{prev}][s{idx}]xfade=transition={transition}:duration={fade_s:.3f}:offset={offset:.3f}[{out_label}]"
            )
            prev = out_label

    audio_idx = next_input
    cmd += [
        "-i", str(audio_source),
        "-filter_complex", ";".join(filters),
        "-map", "[vout]",
        "-map", f"{audio_idx}:a:0",
        "-c:v", "libx264",
        "-preset", "medium" if mode == "kenburns" else "veryfast",
        "-crf", str(crf),
        "-pix_fmt", "yuv420p",
    ]
    if mode != "kenburns":
        cmd += ["-tune", "stillimage"]
    if copy_audio:
        cmd += ["-c:a", "copy"]
    else:
        cmd += [
            "-c:a", "aac",
            "-b:a", "48k",
            "-ar", "24000",
            "-ac", "1",
        ]
    cmd += [
        "-movflags", "+faststart",
        "-shortest",
        str(out_mp4),
    ]
    run(*cmd, cwd=folder)


def _build_shots(guide, scenes, segment_ms):
    descriptors = segment_descriptors(guide)
    shots = []
    for desc, ms in zip(descriptors, segment_ms):
        shots.append({
            "asset": scenes[min(desc["scene_idx"], len(scenes) - 1)],
            "ms": ms,
            "kind": desc["kind"],
            "badge": desc["badge"],
            "title": desc["title"],
            "subtitle": desc["subtitle"],
        })
    return shots


def _generate_text_cards(guide, folder, module, speech):
    """Legacy text-card renderer kept for guides without illustrations (and test_video.py)."""
    cues, parts = [], []
    elapsed = 0
    previous_title = None
    for i, (title, lines) in enumerate(slides(guide)):
        slide_img = folder / f"slide-{i:03}.png"
        voice_mp3 = folder / f"voz-{i:03}.mp3"
        paint(slide_img, title, lines)
        subtitle = [title, *lines] if title != previous_title else lines
        speech(". ".join([title, " ".join(lines)]) if title != previous_title else " ".join(lines), voice_mp3)
        previous_title = title
        part = f"slide-{i:03}.mp4"
        run("ffmpeg", "-y", "-loglevel", "error", "-loop", "1", "-framerate", "10",
            "-i", slide_img.name, "-i", voice_mp3.name, "-c:v", "libx264", "-tune", "stillimage",
            "-preset", "veryfast", "-crf", "28", "-pix_fmt", "yuv420p", "-c:a", "aac",
            "-b:a", "48k", "-ar", "24000", "-t", f"{duration(voice_mp3) / 1000:.3f}",
            part, cwd=folder)
        end = elapsed + duration(folder / part)
        cues.append((elapsed, end, subtitle))
        elapsed = end
        parts.append(f"file '{part}'")
    (folder / "partes.txt").write_text("\n".join(parts), encoding="ascii")
    run("ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "1", "-i", "partes.txt",
        "-c", "copy", "-movflags", "+faststart", f"{module}.mp4", cwd=folder)
    return cues, elapsed, "cards"


def generate(guide, output, speech=narrate, illustration=None, motion="auto"):
    output = Path(output)
    output.mkdir(parents=True, exist_ok=True)
    module = guide["id"]
    if not re.fullmatch(r"[a-z0-9_-]+", module):
        raise ValueError("Identificador de guia inválido.")

    scenes = find_scenes(module, illustration=illustration)
    with tempfile.TemporaryDirectory() as temp:
        folder = Path(temp)
        if not scenes:
            cues, elapsed, used_mode = _generate_text_cards(guide, folder, module, speech)
        else:
            cues = []
            wav_parts = []
            descriptors = segment_descriptors(guide)
            segment_ms = [0] * len(descriptors)
            elapsed = 0
            previous_title = None
            for i, (seg_idx, _, title, lines) in enumerate(sentence_cues_with_segment(guide)):
                voice_mp3 = folder / f"voz-{i:03}.mp3"
                voice_wav = folder / f"voz-{i:03}.wav"
                subtitle = [title, *lines] if title != previous_title else lines
                spoken = ". ".join([title, " ".join(lines)]) if title != previous_title else " ".join(lines)
                speech(spoken, voice_mp3)
                previous_title = title
                # Normalize each cue to 24 kHz mono PCM WAV for exact sample-accurate cue durations.
                run("ffmpeg", "-y", "-loglevel", "error", "-i", voice_mp3.name,
                    "-ar", "24000", "-ac", "1", "-c:a", "pcm_s16le", voice_wav.name, cwd=folder)
                seg_ms = duration(voice_wav)
                segment_ms[min(seg_idx, len(segment_ms) - 1)] += seg_ms
                end = elapsed + seg_ms
                cues.append((elapsed, end, subtitle))
                elapsed = end
                wav_parts.append(f"file '{voice_wav.name}'")

            (folder / "audio.txt").write_text("\n".join(wav_parts), encoding="ascii")
            audio_wav = folder / "audio.wav"
            run("ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "1",
                "-i", "audio.txt", "-c", "copy", audio_wav.name, cwd=folder)

            shots = _build_shots(guide, scenes, segment_ms)
            out_mp4 = folder / f"{module}.mp4"
            if motion == "stillimage":
                _encode_storyboard(folder, shots, audio_wav, out_mp4, "stillimage", crf=28)
                used_mode = "stillimage"
            elif motion == "kenburns":
                for crf in (32, 34, 36):
                    _encode_storyboard(folder, shots, audio_wav, out_mp4, "kenburns", crf=crf)
                    if out_mp4.stat().st_size <= MAX_VIDEO_BYTES:
                        break
                used_mode = "kenburns"
            else:
                for crf in (32, 34, 36):
                    _encode_storyboard(folder, shots, audio_wav, out_mp4, "kenburns", crf=crf)
                    if out_mp4.stat().st_size <= MAX_VIDEO_BYTES:
                        break
                used_mode = "kenburns"
                if out_mp4.stat().st_size > MAX_VIDEO_BYTES:
                    _encode_storyboard(folder, shots, audio_wav, out_mp4, "stillimage", crf=28)
                    used_mode = "stillimage-fallback"

        for fmt in ("srt", "vtt"):
            (folder / f"{module}.{fmt}").write_text(captions(cues, fmt), encoding="utf-8")
        for fmt in ("mp4", "vtt", "srt"):
            shutil.move(str(folder / f"{module}.{fmt}"), str(output / f"{module}.{fmt}"))

    size_bytes = (output / f"{module}.mp4").stat().st_size
    print(f"{module}: {elapsed / 1000:.1f} s, {size_bytes / (1024 * 1024):.2f} MiB ({used_mode}, {len(cues)} cues)")
    return {"id": module, "duration_seconds": round(elapsed / 1000), "size_bytes": size_bytes, "mode": used_mode, "cues": len(cues)}


def _parse_vtt_durations_ms(vtt_path):
    """Parse cue durations (end - start in ms) from an existing WebVTT file."""
    pattern = re.compile(r"(\d{2}):(\d{2}):(\d{2})\.(\d{3})\s+-->\s+(\d{2}):(\d{2}):(\d{2})\.(\d{3})")
    durations = []
    for match in pattern.finditer(Path(vtt_path).read_text(encoding="utf-8")):
        h1, m1, s1, ms1, h2, m2, s2, ms2 = (int(g) for g in match.groups())
        start = ((h1 * 60 + m1) * 60 + s1) * 1000 + ms1
        end = ((h2 * 60 + m2) * 60 + s2) * 1000 + ms2
        durations.append(max(0, end - start))
    return durations


def reencode_with_existing_audio(guide, output, source_mp4, source_vtt, motion="kenburns", illustration=None):
    """Re-encode video motion reusing existing narration audio & VTT section boundaries for exact subtitle parity."""
    output = Path(output)
    output.mkdir(parents=True, exist_ok=True)
    module = guide["id"]
    scenes = find_scenes(module, illustration=illustration)
    if not scenes:
        raise ValueError(f"Sem ilustrações para {module}.")

    descriptors = segment_descriptors(guide)
    cues_meta = list(sentence_cues_with_segment(guide))
    cue_durations = _parse_vtt_durations_ms(source_vtt)
    if len(cue_durations) != len(cues_meta):
        raise ValueError(f"Contagem de legendas diferente para {module}: {len(cue_durations)} vs {len(cues_meta)}")

    segment_ms = [0] * len(descriptors)
    for (seg_idx, _, _, _), seg_ms in zip(cues_meta, cue_durations):
        segment_ms[min(seg_idx, len(segment_ms) - 1)] += seg_ms

    # Ensure total video length matches or slightly exceeds audio duration so -shortest clips cleanly.
    audio_ms = duration(source_mp4)
    total_shot_ms = sum(segment_ms)
    if audio_ms > total_shot_ms:
        segment_ms[-1] += audio_ms - total_shot_ms

    shots = _build_shots(guide, scenes, segment_ms)
    with tempfile.TemporaryDirectory() as temp:
        folder = Path(temp)
        out_mp4 = folder / f"{module}.mp4"
        if motion == "stillimage":
            _encode_storyboard(
                folder, shots, Path(source_mp4), out_mp4,
                mode="stillimage",
                crf=28,
                copy_audio=True,
            )
            used_crf = 28
        else:
            used_crf = 32
            for crf in (32, 34, 36):
                used_crf = crf
                _encode_storyboard(
                    folder, shots, Path(source_mp4), out_mp4,
                    mode="kenburns",
                    crf=crf,
                    copy_audio=True,
                )
                if out_mp4.stat().st_size <= MAX_VIDEO_BYTES:
                    break
        shutil.move(str(out_mp4), str(output / f"{module}.mp4"))

    size_bytes = (output / f"{module}.mp4").stat().st_size
    print(f"{module}: {audio_ms / 1000:.1f} s, {size_bytes / (1024 * 1024):.2f} MiB ({motion}, crf={used_crf}, {len(shots)} shots, reuse-audio, {len(cue_durations)} cues)")
    return {"id": module, "duration_seconds": round(audio_ms / 1000), "size_bytes": size_bytes, "mode": motion, "cues": len(cue_durations)}


def bundle_to_android(module_id, source_dir, copy_vtt=True):
    raw_dir = MAIN / "res/raw"
    sub_pt_dir = MAIN / "assets/subtitles/pt"
    raw_dir.mkdir(parents=True, exist_ok=True)
    sub_pt_dir.mkdir(parents=True, exist_ok=True)
    raw_dst = raw_dir / f"{safe_raw_name(module_id)}.mp4"
    vtt_dst = sub_pt_dir / f"{module_id}.vtt"
    shutil.copy2(source_dir / f"{module_id}.mp4", raw_dst)
    if copy_vtt and (source_dir / f"{module_id}.vtt").is_file():
        shutil.copy2(source_dir / f"{module_id}.vtt", vtt_dst)
    return raw_dst, vtt_dst


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("module_id", nargs="?", help="Guide ID (or use --all)")
    parser.add_argument("--all", action="store_true", help="Generate all bundled guides")
    parser.add_argument("--bundle-android", action="store_true", help="Copy MP4 to res/raw and PT VTT to assets/subtitles/pt")
    parser.add_argument("--motion", choices=("auto", "kenburns", "stillimage"), default="auto")
    parser.add_argument("--reuse-audio", action="store_true", help="Reuse bundled res/raw narration audio and PT VTT cue timings")
    args = parser.parse_args()
    for executable in ("ffmpeg", "ffprobe"):
        if not shutil.which(executable):
            parser.error(f"Instale {executable} e coloque-o no PATH.")
    modules = json.loads((MAIN / "assets/conteudo.json").read_text(encoding="utf-8"))["modulos"]
    if args.all:
        targets = modules
    else:
        guide = next((g for g in modules if g["id"] == args.module_id), None)
        if guide is None:
            parser.error("Guias disponíveis: " + ", ".join(g["id"] for g in modules))
        targets = [guide]

    out_dir = HERE / "output"
    for guide in targets:
        if args.reuse_audio:
            raw_src = MAIN / "res/raw" / f"{safe_raw_name(guide['id'])}.mp4"
            vtt_src = MAIN / "assets/subtitles/pt" / f"{guide['id']}.vtt"
            reencode_with_existing_audio(
                guide, out_dir, raw_src, vtt_src,
                motion="kenburns" if args.motion == "auto" else args.motion,
            )
            if args.bundle_android:
                bundle_to_android(guide["id"], out_dir, copy_vtt=False)
        else:
            generate(guide, out_dir, motion=args.motion)
            if args.bundle_android:
                bundle_to_android(guide["id"], out_dir, copy_vtt=True)


if __name__ == "__main__":
    main()
