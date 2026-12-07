# FoldMail MCP

Napojí tvoje IMAP schránky (tie isté ako vo FoldMail) na **Claude** a **Grok**.

Nástroje: `list_accounts`, `list_folders`, `search_emails`, `read_email`,
`conversation_with` (celá konverzácia s človekom ako vo FoldMail), `send_email` (vypnuté, kým nedáš `"allow_send": true`).
Čítanie nikdy neoznačí e-mail ako prečítaný.

## 1. Nastavenie (Mac)

```bash
cd mcp
cp accounts.example.json accounts.json   # vyplň účty
python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
```

Gmail / iCloud / Outlook: použi **app password** (nie bežné heslo).
`accounts.json` obsahuje heslá a token – nedávaj ho na GitHub (je v `.gitignore`).

## 2. Claude Desktop (len Mac, najjednoduchšie)

Do `~/Library/Application Support/Claude/claude_desktop_config.json`:

```json
{ "mcpServers": { "foldmail": {
  "command": "/CESTA/foldmail/mcp/.venv/bin/python",
  "args": ["/CESTA/foldmail/mcp/foldmail_mcp.py", "--stdio"]
} } }
```

Reštartuj Claude Desktop.

## 3. Claude na mobile/webe + Grok (cez internet)

Claude aj Grok sa pripájajú zo svojich serverov, takže potrebujú verejnú HTTPS adresu.
Najjednoduchšie je ngrok so stálou bezplatnou doménou:

1. `brew install ngrok` → `ngrok config add-authtoken <token z dashboard.ngrok.com>`
2. V ngrok dashboarde si zober bezplatnú statickú doménu (napr. `rado-mail.ngrok-free.app`).
3. `./start.sh rado-mail.ngrok-free.app` – vypíše URL v tvare
   `https://rado-mail.ngrok-free.app/<TOKEN>/mcp`

Potom:
- **Claude**: Customize → Connectors → Add custom connector → vlož URL → bez prihlásenia (No sign-in).
- **Grok**: grok.com/connectors → New Connector → Custom → vlož URL.

Token v URL je heslo – nikomu ju neposielaj. Nový token: zmaž `"token"` z `accounts.json` a reštartuj.
Server beží len kým je Mac zapnutý a `start.sh` beží.

## Odosielanie

`"allow_send": true` v `accounts.json` + `smtp_host` pri účte. Claude/Grok sa majú pred odoslaním opýtať.
