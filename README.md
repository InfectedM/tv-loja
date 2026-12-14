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
- Ao aplicar um tema, a dock, as apps escondidas e a app de TV em direto ficam como estavam.

## Publicar

```bash
python3 tools/publish.py --source ../cleanyourtv   # compila tudo para dist/
python3 tools/publish.py --release v1              # publica dist/ como release
```

Precisa do JDK 17 ou mais recente, do Android SDK 34 e do `gh`.
