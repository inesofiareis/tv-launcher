# Launcher Cinema — HY450MAX

Ecrã inicial personalizado para o projetor Magcubic HY450MAX (Android 14), feito a partir do design "D · Cinema".

## O que faz

- Fila de apps: YouTube, Stremio, Spotify, Wizards, Google Play, Browser e Todas.
- Cada app tem a sua preview: o fundo muda de cor e de cena quando o foco passa para ela.
- Três fundos (Aurora, Anéis, Lua). O botão "Fundo" alterna entre eles e a escolha fica guardada.
- Saudação automática: Bom dia (6h–13h), Boa tarde (13h–20h), Boa noite.
- Atalhos: HDMI, USB, Bluetooth, Imagem, Definições.
- **Manter OK carregado** numa app ou num atalho permite escolher outra app para esse lugar. Se o teu comando tiver a tecla Menu, também funciona.
- Wi-Fi e Bluetooth no canto ficam mais apagados quando estão desligados.

## 1. Gerar o APK (sem instalar nada)

1. Cria um repositório novo no GitHub (pode ser privado).
2. Envia esta pasta para lá. Pelo site, usa "Add file → Upload files" e arrasta o conteúdo da pasta, incluindo `.github` e `gradle`.
3. Abre o separador **Actions**. O workflow "Gerar APK" corre sozinho e demora cerca de 5 minutos.
4. No fim, abre a execução e descarrega **LauncherCinema-apk** em "Artifacts". Vem em .zip, com o `app-release.apk` lá dentro.

Em alternativa, abre a pasta no **Android Studio** e usa *Build → Build APK(s)*.

## 2. Instalar no projetor

- Copia o APK para uma pen e abre-o no projetor com o gestor de ficheiros, ou
- usa o "Send Files to TV", ou
- usa ADB: `adb connect IP_DO_PROJETOR` e depois `adb install app-release.apk`.

O Android pode pedir para permitires "instalar apps desconhecidas" à app que estás a usar para instalar.

## 3. Pôr como ecrã inicial

Primeiro tenta pelas definições: **Definições → Apps → Apps predefinidas → App inicial → Launcher Cinema**.
Também podes carregar no botão Home depois de instalar: se aparecer a pergunta "Que app inicial?", escolhe **Launcher Cinema** → **Sempre**.

Se nada disto aparecer (alguns Magcubic escondem a opção), faz pelo ADB, a partir do PC:

```bash
# 1. Ativa a depuração: Definições → Sobre → carrega 7x em "Versão" → Opções de programador → Depuração USB/ADB
adb connect IP_DO_PROJETOR

# 2. Define o Launcher Cinema como app inicial
adb shell cmd package set-home-activity pt.ines.launcher/.MainActivity
```

Se o launcher da Magcubic continuar a aparecer depois de reiniciar, descobre o nome dele e desativa-o. Desativar não é desinstalar, por isso dá sempre para voltar atrás.

```bash
adb shell cmd package query-activities -a android.intent.action.MAIN -c android.intent.category.HOME
# aparece algo como com.xxx.launcher — desativa esse (NÃO o pt.ines.launcher):
adb shell pm disable-user --user 0 com.xxx.launcher

# para voltar atrás:
adb shell pm enable com.xxx.launcher
```

## 4. Primeiros acertos

- **HDMI:** o launcher tenta abrir a entrada HDMI pelo sistema de TV do Android. Se no teu projetor abrir outra coisa, mantém OK carregado em HDMI e escolhe a app de "fonte de entrada" da Magcubic.
- **USB e Imagem (keystone/foco):** funcionam da mesma forma. Mantém OK carregado e escolhe a app certa, que normalmente é o gestor de ficheiros e as definições de imagem da Magcubic.
- **Wizards e Browser:** são encontrados pelo nome. Se escolher a app errada, mantém OK carregado e troca.

## Estrutura

- `LauncherApp.kt`: ecrã inicial e ecrã "Todas as apps".
- `Background.kt`: fundos Aurora, Anéis e Lua.
- `Theme.kt`: cores de cada app, fontes e ícones.
- `Apps.kt`: apps instaladas, atalhos e preferências.
- `Components.kt`: cartões, botões e controlo pelo comando.

Fontes: Space Grotesk e Inter (SIL Open Font License, ver `licenses/`).
