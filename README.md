# Launcher Cinema — HY450MAX

Ecrã inicial personalizado para o projetor Magcubic HY450MAX (Android 14)

## O que faz

- Fila de apps: YouTube, Stremio, Spotify, Wizards, Google Play, Browser e Todas.
- Cada app tem a sua preview: o fundo muda de cor e de cena quando o foco passa para ela, e o ícone da app aparece em grande no centro do fundo (sobre a lua, no meio dos anéis ou na aurora), com um brilho da cor dela.
- Com rato ou air mouse, basta passar por cima de uma app para lhe dar o foco.
- Três fundos (Aurora, Anéis, Lua). O botão "Fundo" alterna entre eles e a escolha fica guardada.
- Saudação automática: Bom dia (6h–13h), Boa tarde (13h–20h), Boa noite.
- Atalhos: HDMI, USB, Bluetooth, Imagem, Definições.
- **Manter OK carregado** numa app ou num atalho permite escolher outra app para esse lugar. Se o teu comando tiver a tecla Menu, também funciona.
- Wi-Fi e Bluetooth no canto ficam mais apagados quando estão desligados.
- **Tornar app inicial:** na primeira vez que abres o launcher, o Android pergunta se o queres como app inicial. Enquanto não for, há um botão "Tornar app inicial" na barra de cima, que desaparece sozinho quando ficar definido.
- No canto de baixo aparecem a versão e o IP do projetor (útil para o ADB).

```bash
# 1. Ativa a depuração: Definições → Sobre → carrega 7x em "Versão" → Opções de programador → Depuração USB/ADB
adb connect IP_DO_PROJETOR

# 2. Define o Launcher Cinema como app inicial
adb shell cmd package set-home-activity pt.ines.launcher/.MainActivity
```

Se o launcher da Magcubic continuar a aparecer depois de reiniciar, descobre o nome dele e desativa-o. Desativar não é desinstalar, por isso dá sempre para voltar atrás.

## Estrutura

- `LauncherApp.kt`: ecrã inicial e ecrã "Todas as apps".
- `Background.kt`: fundos Aurora, Anéis e Lua.
- `Theme.kt`: cores de cada app, fontes e ícones.
- `Apps.kt`: apps instaladas, atalhos e preferências.
- `Components.kt`: cartões, botões e controlo pelo comando.

Fontes: Space Grotesk e Inter (SIL Open Font License, ver `licenses/`).
