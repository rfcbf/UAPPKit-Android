# UAPPKit para Android

Sugestões, roadmap, novidades, sobre o app, sobre o desenvolvedor e funil de assinatura do UAPP nos apps Android.
É o mesmo contrato e os mesmos textos do UAPPKit do iPhone 2.5.0.

## Usar num app

```kotlin
class MeuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UAPPKit.setup(this, projectId = "slug-do-app", theme = cores, locale = idiomaDoApp)
    }
}

UAPPKit.identify(userId, displayName)      // ao entrar na conta
UAPPKit.reset()                            // ao sair ou excluir a conta
UAPPKit.track(UAPPFunnelEvent.AppOpened)   // a cada volta ao app (o kit ignora repetição em 30 minutos)
UAPPKit.showFeedback(context)              // também showRoadmap, showChangelog, showAbout e showDeveloperAbout
```

- `projectId` é o `public_slug` do app no UAPP.
- A participação é anônima: vai um número sorteado para a instalação e, se houver, o nome da pessoa. O `userId` e os
  `traits` não saem do aparelho.
- Sem internet, os eventos do funil esperam no aparelho e saem no próximo `setup`.
- Tela fechada no painel do UAPP aparece como "conteúdo não disponível".

## Mexer no kit

```bash
./gradlew :uappkit:testDebugUnitTest :uappkit:koverVerify   # testes e cobertura mínima de 85%
python3 scripts/gerar_textos.py                             # copia os textos do UAPPKit do iPhone (../UAPPKit)
./gradlew :exemplo:installDebug                             # app de exemplo, no UAPP DEV
```

Texto novo nasce no `Localizable.xcstrings` do iPhone. O script leva para `assets` só as chaves citadas no código.
Idioma sem tradução (como o russo) cai no inglês.

## Diferenças para o iPhone

| No iPhone | No Android |
| --- | --- |
| Conta UAPP e avaliações | Ficaram de fora: os apps não usam |
| Atualização ao vivo | Atualiza ao voltar para a tela ou puxando a lista |
| Tradução automática e perfil público do autor | Ficaram de fora |
| "Avaliar" abre a App Store | Abre o Google Play |
| "Meus apps" mostra todos | Só os que têm endereço do Google Play (`playStoreURL`) |
| Novidade só de aparelho Apple aparece | Não aparece |

O que falta no servidor para as duas últimas linhas está em [`servidor/`](servidor/), escrito e testado, sem publicar.
