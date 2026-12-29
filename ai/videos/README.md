# Vídeos educativos dos guias de saúde

O script [generate_guide_video.py](generate_guide_video.py) integra a componente de Inteligência Artificial (IA) do VendanzaCare e produz os vídeos educativos dos 12 guias de saúde incluídos na aplicação Android. Lê apenas os textos públicos de [conteudo.json](../../app/src/main/assets/conteudo.json), sem aceder a dados de utilizadores.

A narração em português europeu usa `edge-tts` com a voz `pt-PT-RaquelNeural` (velocidade `-15%`). O áudio de cada frase é normalizado e concatenado em WAV PCM mono a 24 kHz para manter os timestamps das legendas WebVTT alinhados sem deriva temporal.

## Pipeline visual

Para cada guia, o gerador procura recursos visuais em `ai/videos/illustrations/` (pasta ignorada no Git):

- Se existirem três clips animados (`<id>_1..3` em `.mp4`, `.mov` ou `.webm`), o script remove o áudio original dos clips e sincroniza-os com a narração em português.
- Caso contrário, utiliza as três ilustrações 16:9 (`<id>_1..3` em `.jpeg`, `.jpg`, `.png` ou `.webp`), compondo 5 a 6 planos por guia com movimentos de câmara Ken Burns (`854x480`, 20 fps), transições suaves, faixa de abertura animada e etiqueta de capítulo no canto superior esquerdo.
- Se não existirem ilustrações para um guia, recorre a cartões de texto com a fonte Atkinson Hyperlegible Next (`960x540`).

Um ajuste automático de compressão (CRF `32`, `34` ou `36`) mantém cada ficheiro abaixo de 2,2 MiB. Os 12 vídeos incluídos em `app/src/main/res/raw/guia_<id>.mp4` ocupam 23,31 MiB no total e funcionam completamente offline.

## Gerar ou atualizar vídeos

Instale Python 3.10+ e confirme que `ffmpeg` e `ffprobe` (com `libx264`) estão no `PATH`. A partir da raiz do repositório:

```sh
python -m pip install -r ai/videos/requirements.txt
python ai/videos/generate_guide_video.py identificacao --bundle-android
```

Opções disponíveis:

- `--all`: processa os 12 guias de uma vez.
- `--bundle-android`: copia o MP4 final para `app/src/main/res/raw/guia_<id>.mp4` (substituindo `-` por `_`, como em `guia_uso_seguro.mp4`) e as legendas portuguesas para `app/src/main/assets/subtitles/pt/<id>.vtt`.
- `--motion auto|kenburns|stillimage`: seleciona o modo visual (`kenburns` para movimento contínuo a `854x480` e 20 fps; `stillimage` para fotogramas estáticos a `960x540` e 12 fps com transições).
- `--reuse-audio`: reutiliza o áudio narrado já presente em `res/raw/` e preserva os timestamps exatos das legendas `.vtt` em português e inglês ao recodificar o vídeo.

```sh
python ai/videos/generate_guide_video.py --all --motion kenburns --reuse-audio --bundle-android
```

## Legendas sincronizadas em português e inglês

As legendas não são gravadas sobre a imagem. Ficam em ficheiros WebVTT separados em `app/src/main/assets/subtitles/pt/` (12 ficheiros) e `app/src/main/assets/subtitles/en/` (12 ficheiros), com o mesmo número de blocos e os mesmos tempos de início e fim. Em modo inglês, a aplicação mantém a narração em português e mostra as legendas em inglês com a indicação "Portuguese narration · English subtitles".

## Reprodução no Android

O [AssetsContentParser](../../app/src/main/java/pt/upca/vendanzacare/services/local/AssetsContentParser.kt) verifica primeiro se existe um ficheiro externo em `files/guias/` e, caso não exista, resolve automaticamente o recurso local através do mapa estático `BUNDLED_VIDEOS` (`R.raw.guia_<id>`), garantindo que o R8 mantém os 12 vídeos nas compilações de lançamento.

O [GuideVideoPlayer](../../app/src/main/java/pt/upca/vendanzacare/ui/guides/detail/GuideVideoPlayer.kt) usa o `VideoView` nativo do Android com controlos em Jetpack Compose: barra de progresso interativa (`Slider`), saltos de `-10 s` e `+10 s`, botões Pausa/Retomar e Repetir, paragem automática da leitura TTS ao iniciar o vídeo e caixa de legendas de alto contraste abaixo do vídeo, ajustável até 200% de tamanho de texto.

## Testes

O comando `python -m unittest discover -s ai` inclui [test_video.py](../test_video.py), que valida a geração de MP4 (`h264`) e a coerência dos tempos WebVTT e SRT com áudio de teste local. Do lado Android, [ContentAssetsTest.kt](../../app/src/test/java/pt/upca/vendanzacare/ContentAssetsTest.kt) verifica que os 12 vídeos cumprem o limite de tamanho e que todas as 24 pistas de legendas PT e EN mantêm paridade exata de blocos e timestamps.

Consulte [ai/README.md](../README.md) para a visão geral da componente de IA.
