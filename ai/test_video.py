import importlib.util
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path


@unittest.skipUnless(importlib.util.find_spec("PIL") and shutil.which("ffmpeg") and shutil.which("ffprobe"),
                     "Instale os requisitos de vídeos e o FFmpeg para o ensaio de codificação.")
class VideoTests(unittest.TestCase):
    def test_mp4_and_caption_times_with_local_test_audio(self):
        from videos.generate_guide_video import duration, generate

        def local_audio(text, output):
            self.assertTrue(text)
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "lavfi", "-i",
                            "sine=frequency=440:duration=1", str(output)], check=True)

        guide = {"id": "ensaio", "titulo": "Ensaio", "resumo": "Primeira frase.",
                 "seccoes": [{"titulo": "Texto", "texto": "Segunda frase."}]}
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp)
            generate(guide, path, local_audio)
            self.assertGreaterEqual(duration(path / "ensaio.mp4"), 2000)
            for ext in ("vtt", "srt"):
                text = (path / f"ensaio.{ext}").read_text(encoding="utf-8")
                self.assertEqual(text.count(" --> "), 2)
                self.assertLess(text.index("Primeira frase."), text.index("Segunda frase."))
            codec = subprocess.check_output(["ffprobe", "-v", "error", "-select_streams", "v:0",
                "-show_entries", "stream=codec_name", "-of", "csv=p=0", str(path / "ensaio.mp4")], text=True)
            self.assertEqual(codec.strip(), "h264")
