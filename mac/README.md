# FoldMail pre Mac

Kópia Android appky FoldMail pre macOS (Compose Multiplatform Desktop). Vzhľad aj funkcie sú rovnaké
ako na Androide, vrátane mäkkého 3D štýlu.

## Spustenie a build

```
cd mac
./gradlew run            # spustí appku bez balenia
./gradlew packageDmg     # DMG v build/compose/binaries/main/dmg/
```

## Aktualizácia jedným príkazom

Raz v Termináli:
```
echo "alias foldmail-update='curl -fsSL https://raw.githubusercontent.com/freerado-dev/foldmail/main/mac/update.sh | bash'" >> ~/.zshrc
source ~/.zshrc
```
Potom vždy stačí `foldmail-update`: stiahne najnovšiu verziu, postaví ju, nahradí FoldMail v Aplikáciách a spustí ho.

## Čo je navyše oproti Androidu (Mac)

- **Červené tlačidlo okno len skryje**, appka beží ďalej v lište (ikona obálky hore), kontroluje poštu
  a hlási nové emaily. Ukončenie: ⌘Q alebo ikona v lište → Ukončiť. Klik na ikonu v Docku okno vráti.
- **Kontrola pošty:** pri otvorenom okne každú minútu, pri zavretom podľa intervalu v Nastaveniach.
- **Odznak na Docku** s počtom neprečítaných (náhrada Android widgetu).
- **Menu a skratky:** ⌘N nový email, ⌘R skontrolovať poštu, ⌘F hľadať, ⌘1 všetky emaily,
  ⇧⌘D koncepty, ⌘, nastavenia, ⌘W zavrieť okno, Esc späť.
- **Gesto dvoma prstami** na trackpade: doľava na riadku odkryje akcie, doprava otvorí panel s účtami.
- **Prílohy pretiahnutím** súborov z Findera do nového emailu alebo do otvoreného chatu.
- **Koncepty si pamätajú aj prílohy** (skopírujú sa do `~/Library/Application Support/FoldMail/drafts`).
- Veľkosť a poloha okna sa pamätajú.

## Gmail účet – nastavenie (raz)

Na Macu treba OAuth klienta typu **Desktop app**. Môže byť v tom istom Google Cloud projekte ako Android klient.

1. Otvor https://console.cloud.google.com/apis/credentials a vyber projekt FoldMail.
   (Gmail API musí byť zapnuté a tvoj Gmail musí byť v *OAuth consent screen → Test users*, rovnako ako pre Android.)
2. **Create credentials → OAuth client ID → Application type: Desktop app**, názov napr. „FoldMail Mac“ → Create.
3. V okne s výsledkom klikni **Download JSON**.
4. Vo FoldMail: **Nastavenia → Gmail → Načítať JSON súbor…** a vyber stiahnutý súbor.
5. Bočný panel (potiahnutie doprava) → **Pridať Google účet**. Otvorí sa prehliadač, prihlás sa a povoľ prístup.
   Ak Google ukáže „Google hasn't verified this app“, klikni *Continue* (appka je v režime Testing).

Prihlásenie si appka pamätá (obnovovací token je uložený zašifrovaný). V režime Testing ho Google
po 7 dňoch zneplatní, vtedy stačí účet pridať znova.
