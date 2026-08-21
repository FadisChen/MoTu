# Bundled viewer libraries

These files are vendored for offline rendering:

- `markdown-it.min.js` — markdown-it 14.3.0, MIT License
  - Source: https://www.npmjs.com/package/markdown-it
  - SHA-256: `70FE17BD06C7FA819F03A1ED10957904318103624198845DC893B309BF495E28`
- `mermaid.min.js` — Mermaid 11.16.0, MIT License
  - Source: https://www.npmjs.com/package/mermaid
  - SHA-256: `74D7C46DABCA328C2294733910A8AA1ED0C37451776E8D5295DA38A2B758FB9B`
- `../fonts/JetBrainsMono-Regular.woff2` — `@fontsource/jetbrains-mono` 5.3.0, JetBrains Mono Latin 400, OFL-1.1
  - Source package: https://www.npmjs.com/package/@fontsource/jetbrains-mono
  - SHA-256: `14425BA9C695763C1547F48A206B7AA60350A33AE23DE09F0407877F3FCD89EB`

The app does not fetch either library from a network at runtime.
