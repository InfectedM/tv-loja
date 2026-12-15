# tv-loja

Uma loja para a TV: instala add-ons e aplica temas do [CleanYourTV](https://github.com/Gathin23/cleanyourtv)
a partir das releases deste repositório. Aparece como o cartão **Loja** no ecrã inicial do launcher.

## Instalar

```bash
adb install -r tvloja.apk
adb shell pm grant com.infectedm.tvloja android.permission.WRITE_SECURE_SETTINGS   # para os temas
adb shell appops set com.infectedm.tvloja REQUEST_INSTALL_PACKAGES allow           # para os add-ons
```

- O launcher e a loja têm de ser assinados com a mesma chave que os add-ons: a loja recusa outras.
- Para um tema aparecer ao carregar em Home, o launcher precisa de `launcher.patch`.
- Antes do primeiro tema, a loja guarda o que a TV tinha; **Repor o meu tema** volta a esse.
- Um tema nunca muda a dock, as apps escondidas, a app de TV em direto, o painel de definições, o relógio de inatividade
  nem os atalhos do comando (`app_keys`, `volume_pauses_filter`).

## Atualizações

A loja compara o que está instalado com a release mais recente e mostra **Atualizar tudo**: add-ons,
launcher e a própria loja. O Android pede um OK em cada app.

O launcher publicado não leva definições de ninguém. A dock, as apps escondidas e a app de TV em direto
têm de estar no `config.json` da TV (`dock_apps`, `hidden_apps`, `live_tv_package`); um `theme.sh` corrido
do PC substitui esse ficheiro. Se um launcher novo não arrancar, só o ADB o resolve.

## Publicar

```bash
python3 tools/publish.py --source ../cleanyourtv   # compila tudo para dist/
python3 tools/publish.py --release v1              # publica dist/ como release
```

Precisa do JDK 17 ou mais recente, do Android SDK 34 e do `gh`.
