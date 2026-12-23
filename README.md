# Atomic Player IPTV (Android — Kotlin + Jetpack Compose)

Aplicativo IPTV funcional em **Kotlin + Jetpack Compose + Media3 ExoPlayer**, pronto para compilar no **GitHub Actions**.

## Funcionalidades Reais Implementadas
- **Xtream Codes API (`player_api.php`)**: Autenticação real, validade da conta, categorias e streams de TV ao Vivo, Filmes (VOD + sinopse/elenco/duração), Séries (temporadas e episódios reais) e EPG curto.
- **Parser & Downloader M3U / M3U8**: Download via OkHttp de URLs `.m3u/.m3u8` e leitura de arquivos locais via Storage Access Framework (SAF), extraindo `tvg-logo`, `group-title` e URLs de stream.
- **Importador `.TXT`**: Extração automática de links HTTP/HTTPS de arquivos `.txt` locais.
- **Persistência Local (`SharedPreferences`)**: Contas salvas, conta ativa, favoritos, Minha Lista e configurações persistem ao fechar o app.
- **Player Media3 ExoPlayer Real**: Reprodução ao vivo no mini-player da grade de canais e em tela cheia, com buffer e proporção de tela configuráveis.
- **Teste de Velocidade Real & VPN do Sistema**: Medição real de download (Mbps), ping e jitter via OkHttp, além de detecção de VPN ativa (`TRANSPORT_VPN`) e atalho para as configurações de VPN do Android.
