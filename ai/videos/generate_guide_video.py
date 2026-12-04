"""Narrate one bundled public guide. No patient input is accepted."""
import argparse
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile

from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent
MAIN = HERE.parents[1] / "app/app/src/main"
VOICE = "pt-PT-RaquelNeural"
RATE = "-15%"
WIDTH, HEIGHT = 960, 540
INK, PAPER, BLUE = "#142D47", "#FAF7EF", "#07568D"


def font(name, size):
    return ImageFont.truetype(str(MAIN / f"res/font/atkinson_{name}.ttf"), size)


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


def slides(guide):
    groups = [(guide["titulo"], [guide["resumo"]])]
    for section in guide["seccoes"]:
        groups.append((section["titulo"], [section["texto"], *section.get("pontos", [])]))
    face = font("regular", 48)
    for title, paragraphs in groups:
        for paragraph in paragraphs:
            for sentence in re.split(r"(?<=[.!?])\s+", paragraph.strip()):
                lines = wrap(sentence, face, WIDTH - 96)
                for i in range(0, len(lines), 3):
                    yield title, lines[i:i + 3]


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
    edge_tts.Communicate(text, VOICE, rate=RATE).save_sync(str(path))


def generate(guide, output, speech=narrate):
    output.mkdir(parents=True, exist_ok=True)
    module = guide["id"]
    if not re.fullmatch(r"[a-z0-9_-]+", module):
        raise ValueError("Identificador de guia inválido.")
    with tempfile.TemporaryDirectory() as temp:
        folder = Path(temp)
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
        for fmt in ("srt", "vtt"):
            (folder / f"{module}.{fmt}").write_text(captions(cues, fmt), encoding="utf-8")
        for fmt in ("mp4", "vtt", "srt"):
            shutil.move(str(folder / f"{module}.{fmt}"), str(output / f"{module}.{fmt}"))
    print(f"{module}: {elapsed / 1000:.1f} s, {(output / (module + '.mp4')).stat().st_size / 1e6:.2f} MB")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("module_id")
    args = parser.parse_args()
    for executable in ("ffmpeg", "ffprobe"):
        if not shutil.which(executable):
            parser.error(f"Instale {executable} e coloque-o no PATH.")
    modules = json.loads((MAIN / "assets/conteudo.json").read_text(encoding="utf-8"))["modulos"]
    guide = next((g for g in modules if g["id"] == args.module_id), None)
    if guide is None:
        parser.error("Guias disponíveis: " + ", ".join(g["id"] for g in modules))
    generate(guide, HERE / "output")


if __name__ == "__main__":
    main()
