# Vídeos dos guias

A produção decorre num computador. O gerador lê apenas os módulos educativos incluídos em `app/app/src/main/assets/conteudo.json`. A voz portuguesa `pt-PT-RaquelNeural` é sintetizada a −15% pelo serviço online usado por edge-tts. Esta etapa usa internet, sem chave de API nem subscrição paga. As fotografias, nomes de pessoas, perguntas e listas de medicação ficam fora deste processo. [Projeto edge-tts](https://github.com/rany2/edge-tts)

## Gerar um guia

Instale Python 3.10 ou superior, FFmpeg e ffprobe com o codificador libx264 no PATH. Na raiz do repositório, com um ambiente virtual ativo, execute os comandos seguintes.

```sh
python -m pip install -r ai/videos/requirements.txt
python ai/videos/generate_guide_video.py identificacao
```

O identificador vem de `modulos[].id`. Um identificador desconhecido apresenta as opções disponíveis. O gerador mede o texto com a fonte Atkinson da aplicação, divide as frases por ecrãs de até três linhas e narra cada bloco. O Pillow desenha texto claro sobre azul-noite, em 960 × 540. O FFmpeg codifica H.264, 10 imagens por segundo, cor yuv420p e áudio AAC a 48 kbit/s. A duração de cada segmento codificado determina o início e o fim da legenda.

A geração usa uma pasta temporária do sistema. No Windows, essa pasta fica fora do diretório do projeto, por isso o FFmpeg recebe nomes de ficheiro relativos e é invocado com `cwd` na pasta temporária. Assim os caminhos não colidem com o limite de comprimento nem com as permissões do perfil.

Em `output/` ficam o MP4 com legendas grandes gravadas na imagem, o SRT e o WebVTT em UTF-8. A meta de distribuição é cerca de 1–2 MB por guia, conforme a duração. O programa apresenta a dimensão real. Para uma cópia WebM opcional, use o MP4 como entrada.

O guia de identificação foi gerado com a voz real: `identificacao.mp4` ficou com 71,0 s e 0,57 MB, acompanhado do SRT e do VTT. Os três ficheiros estão em `output/`, que não entra no Git nem no APK.

```sh
ffmpeg -i ai/videos/output/identificacao.mp4 -c:v libvpx-vp9 -b:v 0 -crf 38 -c:a libopus -b:a 40k ai/videos/output/identificacao.webm
```

## Ver no Android

O ecrã do guia procura `video.ficheiro` na pasta externa da aplicação `files/guias/`. Para a demonstração num dispositivo de desenvolvimento, abra o guia uma vez para criar a pasta e copie o MP4. As legendas já estão na imagem.

```sh
adb push ai/videos/output/identificacao.mp4 /sdcard/Android/data/pt.upca.vendanzacare/files/guias/identificacao.mp4
```

O controlo «Ver vídeo com legendas» inicia a reprodução local. Sem o ficheiro, o guia apresenta a opção de leitura em voz alta. `url` fica reservada à distribuição editorial. O ecrã não faz pedidos a esse endereço. A pasta de saída está excluída do Git e do APK. Antes da distribuição, a ULSBE valida o conteúdo e revê pronúncia, pausas, contraste e legendas.
