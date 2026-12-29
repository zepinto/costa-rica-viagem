# Audioguia GPS: Costa Rica (4 a 12 de janeiro de 2027)

Audioguia para a viagem de carro pela Costa Rica: Alajuela, Arenal e La Fortuna, Río Celeste, a Costanera,
Manuel Antonio, Nauyaca e Uvita. Quando o carro (ou vocês, a pé) entra no círculo de um ponto, a história
desse sítio começa a tocar. Feito a partir da app de Goa ([goa-viagem](https://github.com/zepinto/goa-viagem)).

## O que tem

- **Carrossel de fotos** no ecrã de entrada (a lista `carousel` do `waypoints.json`; `focus` de 0 a 1 é a parte da
  foto que fica quando é cortada: 0 esquerda, 1 direita).
- **9 dias** com o plano de cada dia (estrada, o que reservar, dicas); a lista abre no dia de hoje.
- **34 paragens** numeradas pela ordem da viagem (ex.: aeroporto, Zarcero, Catarata Río Fortuna, Tabacón 1968,
  Místico, Arenal 1968, Río Celeste e o Teñidero, ponte dos crocodilos, El Avión, Manuel Antonio, Isla Damas,
  Nauyaca, cauda da baleia). Muitas tocam da estrada (círculos de 300 m a 1,5 km).
- **9 alternativas e extras** com letras (Museu Juan Santamaría, Sarchí, Grecia, PN Arenal, El Chollín,
  preguiças no Bogarín, Cavernas de Venado, Playa Hermosa, Hacienda Barú).
- **Para ouvir no carro**: 6 conversas (1948 e o exército, café e bananas, antes de Colombo, os bichos,
  o país que se replantou, despedida).
- **Palavras ticas**: "Falar como um tico" narrado e um dicionário de 26 palavras.
- **Choque cultural**: narração e 19 conselhos práticos (estrada, seguro, dinheiro, parques, mar...).
- **Onde comer**: narração, 18 pratos e bebidas, 17 restaurantes em La Fortuna, Río Celeste, Manuel Antonio,
  Quepos, Dominical e Uvita.

Os factos foram pesquisados em dezembro de 2026 (SINAC, sites oficiais, imprensa costa-riquenha); o que não se
conseguiu confirmar está dito nas fichas. Horários e preços mudam: confirmem antes.

## Ficheiros

- `index.html`: a aplicação web (mapa, dias, lista, GPS, áudio); `sw.js`: cache offline
- `waypoints.json`: tudo o conteúdo (dias, pontos, extras, conversas, palavras, cultura, comida)
- `roteiro.md`: o mesmo conteúdo em texto, para ler
- `generate_audio.py`: narração `voz/<id>.mp3` com a ElevenLabs (voz Joana, pt-PT, eleven_v4)
- `make_music.py`: música de fundo `musica/*.mp3` (ElevenLabs Music): tema, floresta, vulcao, pacifico, estrada
- `mix_audio.py`: voz + música em `audio/<id>.mp3` (o que a página e a app tocam)
- `fotos/`: fotos da Wikimedia Commons (autores e licenças em `fotos/CREDITOS.md`)
- `android/`: a app Android nativa (funciona com o ecrã bloqueado)

## Gerar o áudio

A chave vem de `ELEVENLABS_API_KEY` ou de `~/.config/elevenlabs/api_key`.

```
python generate_audio.py --voice nJ5NFqyKb8kn9JBPmo6i
python make_music.py
python mix_audio.py
```

`--only <id> --force` regera um ponto. Cada ponto escolhe a faixa de música com o campo `"music"`
(floresta, vulcao, pacifico, estrada, tema).

## Testar no portátil

```
python -m http.server 8000
```

Abrir `http://localhost:8000/?sim=1`, carregar em Começar e tocar no mapa dentro de um círculo.

## App Android

```
cd android
./gradlew assembleRelease     # app/build/outputs/apk/release/app-release.apk
```

Ao carregar em **Começar**, a app pede a localização e as notificações e fica num serviço em primeiro plano:
o GPS e o áudio continuam com o telemóvel bloqueado (e pelo Bluetooth do carro). Ao entrar num círculo com
precisão melhor que 60 m, o telemóvel vibra e toca a história; se já estiver a tocar outra, fica na fila.
**Simular** liga o modo de teste: tocar no mapa simula a posição.

## Antes de partir

1. Comprar no SINAC (serviciosenlinea.sinac.go.cr) os bilhetes de Manuel Antonio (sáb 9) e do Río Celeste (qui 7).
2. Reservar o Místico (qua 6, 6h–7h), as termas se não for o Baldi, e o catamarã ou o caiaque de domingo.
3. Instalar a APK e abrir a app uma vez com rede (o mapa guarda os mosaicos vistos).
