# Vídeos educativos dos guias de saúde

Uma cópia limpa do repositório permite compilar a aplicação e reproduzir os **12 vídeos MP4 e as 24 pistas WebVTT**. Os vídeos ocupam 23,32 MiB e funcionam sem internet. A reprodução dispensa as ilustrações originais e as ferramentas de geração.

## Reprodução e legendas no Android

O [AssetsContentParser](../../app/src/main/java/pt/upca/vendanzacare/services/local/AssetsContentParser.kt) procura primeiro um vídeo em `files/guias/`. Na ausência desse ficheiro, usa o recurso `R.raw.guia_<id>` indicado em `BUNDLED_VIDEOS`. No nome do recurso, os hífenes do identificador dão lugar a sublinhados, como em `guia_uso_seguro.mp4`. As referências diretas permitem ao R8 conservar os 12 vídeos na versão de distribuição.

O [GuideVideoPlayer](../../app/src/main/java/pt/upca/vendanzacare/ui/guides/detail/GuideVideoPlayer.kt) usa o `VideoView` do Android e controlos em Jetpack Compose. Ao iniciar o vídeo, interrompe a leitura em voz alta. O utente pode fazer uma pausa, retomar ou repetir a reprodução. Pode ainda avançar ou recuar 10 segundos e deslocar a barra de progresso (`Slider`).

A narração é em português europeu. Cada vídeo tem duas pistas de legendas separadas, em `app/src/main/assets/subtitles/pt/` e `app/src/main/assets/subtitles/en/`. Os blocos das duas pistas começam e terminam nos mesmos instantes. Em inglês, a aplicação mantém a narração original e apresenta as legendas em inglês.

As legendas surgem sob o vídeo, numa área de alto contraste com texto ampliável até 200%.

## Produção dos vídeos

O programa [generate_guide_video.py](generate_guide_video.py) integra a componente de Inteligência Artificial (IA). Usa os textos públicos de [conteudo.json](../../app/src/main/assets/conteudo.json), sem consultar dados dos utentes. Para gerar a narração, usa `edge-tts` com a voz `pt-PT-RaquelNeural` e velocidade `-15%`. Nos vídeos ilustrados, o gerador junta as frases em formato WAV PCM mono a 24 kHz. Assim, mantém a narração alinhada com as marcas temporais das legendas.

### Imagens e segmentos de vídeo

O gerador procura recursos para uma a três cenas por guia em `ai/videos/illustrations/`. Aceita os nomes `<id>_1`, `<id>_2` e `<id>_3` ou um único ficheiro com o nome `<id>`.

- Para cada cena, procura primeiro segmentos de vídeo (`.mp4`, `.mov` ou `.webm`). Remove o som original para preservar a narração.
- Também aceita ilustrações (`.jpeg`, `.jpg`, `.png` ou `.webp`). Se faltarem cenas, reutiliza o último recurso disponível.
- Na ausência de imagens, o gerador usa cartões de texto com a letra Atkinson Hyperlegible Next e combina cada cartão diretamente com o segmento MP3 da respetiva frase.

O gerador procura limitar cada vídeo em movimento a **2,2 MiB**. Para isso, experimenta os valores de compressão CRF `32`, `34` e `36`. O teste na JVM admite até **2,4 MiB** por ficheiro.

### Gerar uma nova narração

Use Python 3.10 ou superior, `ffmpeg` com `libx264` e `ffprobe`. Confirme que ambos os programas estão no `PATH`. Execute os comandos na raiz do repositório.

```sh
python -m pip install -r ai/videos/requirements.txt
python ai/videos/generate_guide_video.py identificacao --bundle-android
```

- `--all` processa os 12 guias.
- `--bundle-android` copia o vídeo para `app/src/main/res/raw/guia_<id>.mp4` e as legendas portuguesas para `app/src/main/assets/subtitles/pt/<id>.vtt`. No nome do MP4, substitui os hífenes por sublinhados, como em `guia_uso_seguro.mp4`.
- `--motion auto|kenburns|stillimage` permite escolher o modo visual. O modo `kenburns` aplica movimento a 854 × 480 e 20 fotogramas por segundo. O modo `stillimage` usa imagens estáticas a 960 × 540 e 12 fotogramas por segundo.

### Reutilizar a narração original

**Para voltar a gerar os vídeos ilustrados com `--reuse-audio`, são necessárias as ilustrações originais.** Esses recursos são privados e estão excluídos do Git. Sem os recursos visuais de um guia, esta opção termina com erro.

```sh
python ai/videos/generate_guide_video.py --all --motion kenburns --reuse-audio --bundle-android
```

O gerador recupera a narração do MP4 e lê as marcas temporais das legendas portuguesas. A contagem dos blocos tem de corresponder ao texto do guia. Neste modo, `--bundle-android` substitui o MP4 e mantém as duas pistas WebVTT existentes.

A opção `--reuse-audio` conserva o áudio e as legendas anteriores. **Se alterar o texto narrado, volte a gerar o vídeo sem `--reuse-audio`.** Adapte a tradução inglesa às novas marcas temporais da pista portuguesa. Confirme a duração com `ffprobe` e atualize `duracaoSegundos` nos dois ficheiros JSON, arredondando ao segundo.

## Testes

O comando `python -m unittest discover -s ai` inclui o [test_video.py](../test_video.py). Com áudio gerado localmente, verifica a codificação H.264 do MP4 e a duração mínima de dois segundos. Nas pistas WebVTT e SRT, conta dois blocos e confirma a ordem das frases. O teste não compara os valores exatos das marcas temporais.

Na JVM, o [ContentAssetsTest.kt](../../app/src/test/java/pt/upca/vendanzacare/ContentAssetsTest.kt) verifica o tamanho dos 12 vídeos e compara as 24 pistas de legendas. Cada par deve ter o mesmo número de blocos e marcas temporais idênticas.

Consulte também a [documentação da componente de IA](../README.md).
