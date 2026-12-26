# Vídeos dos guias de saúde

O script [generate_guide_video.py](generate_guide_video.py) gera os vídeos educativos dos 12 guias de saúde incluídos na aplicação Android. Lê apenas os textos públicos de [conteudo.json](../../app/app/src/main/assets/conteudo.json), sem aceder a dados de utilizadores.

A narração em português europeu usa `edge-tts` com a voz `pt-PT-RaquelNeural` (velocidade `-15%`). O áudio de cada frase é concatenado em WAV PCM a 24 kHz para alinhar os timestamps das legendas WebVTT sem deriva temporal.

## Como funciona o pipeline visual

Para cada guia, o gerador procura ilustrações em `ai/videos/illustrations/` (pasta ignorada no Git):

- Se existirem três clips animados (`<id>_1.mp4`, `<id>_2.mp4`, `<id>_3.mp4`), o script remove o áudio original dos clips e sincroniza-os com a narração em português.
- Caso contrário, utiliza as três ilustrações 16:9 (`<id>_1..3.jpeg/.png`), criando 5 a 6 planos por guia com movimentos de câmara Ken Burns (`854×480`, 20 fps), transições suaves, legenda de abertura animada e etiqueta de capítulo no canto superior esquerdo.
- Se não houver ilustrações para um guia, recorre a cartões de texto com a fonte Atkinson Hyperlegible.

Um ajuste automático de compressão (CRF) mantém cada ficheiro abaixo de 2,2 MiB. Os 12 vídeos incluídos em `app/app/src/main/res/raw/guia_<id>.mp4` ocupam 23,31 MiB no total e funcionam completamente offline.

## Gerar ou atualizar vídeos

Instale Python 3.10+ e garanta que `ffmpeg` e `ffprobe` (com `libx264`) estão no `PATH`. A partir da raiz do repositório:

```sh
python -m pip install -r ai/videos/requirements.txt
python ai/videos/generate_guide_video.py identificacao --bundle-android
```

Opções úteis:

- `--all`: processa todos os 12 guias de uma vez.
- `--bundle-android`: copia o MP4 final para `app/app/src/main/res/raw/guia_<id>.mp4` (substituindo `-` por `_`, como `guia_uso_seguro.mp4`) e as legendas portuguesas para `app/app/src/main/assets/subtitles/pt/<id>.vtt`.
- `--motion auto|kenburns|stillimage`: escolhe o modo visual (`kenburns` para movimento contínuo, `stillimage` para fotogramas estáticos com transições).
- `--reuse-audio`: reutiliza o áudio já narrado em `res/raw/` e preserva os timestamps exatos das legendas `.vtt` em português e inglês ao re-codificar o vídeo.

```sh
python ai/videos/generate_guide_video.py --all --motion kenburns --reuse-audio --bundle-android
```

## Legendas sincronizadas em português e inglês

As legendas não são gravadas por cima da imagem. Ficam em ficheiros WebVTT separados em `app/app/src/main/assets/subtitles/pt/` (12 ficheiros) e `app/app/src/main/assets/subtitles/en/` (12 ficheiros), com o mesmo número de blocos e os mesmos tempos de início e fim. Em modo inglês, a aplicação mantém a narração em português e mostra legendas em inglês acompanhadas da indicação "Portuguese narration · English subtitles".

## Reprodução no Android

O [AssetsContentParser](../../app/app/src/main/java/pt/upca/vendanzacare/services/local/AssetsContentParser.kt) verifica primeiro se existe um ficheiro externo em `files/guias/` e, caso não exista, carrega automaticamente o recurso `res/raw/guia_<id>`.

O [GuideVideoPlayer](../../app/app/src/main/java/pt/upca/vendanzacare/ui/guides/detail/GuideVideoPlayer.kt) usa o `VideoView` nativo do Android com controlos em Jetpack Compose: barra de progresso interativa (`Slider`), saltos de `-10 s` e `+10 s`, botões Pausa/Retomar e Repetir, paragem automática da leitura TTS ao iniciar o vídeo e caixa de legendas de alto contraste abaixo do vídeo, ajustável até 200% de tamanho de texto.

## Testes

O conjunto `python -m unittest discover -s ai` inclui [test_video.py](../test_video.py), que valida a geração de MP4 e a coerência dos tempos WebVTT com áudio de teste local. Do lado Android, `ContentAssetsTest.kt` garante que todos os 12 vídeos cumprem o limite de tamanho e que todas as legendas PT e EN mantêm paridade exata de blocos e timestamps.
