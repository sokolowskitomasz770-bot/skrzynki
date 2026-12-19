# Skrzynki
Animowane skrzynki z kluczami (Spigot/Paper 1.20+).

## Jak zbudować plik .jar
**Wariant A (najprościej, bez instalowania niczego):** wrzuć ten folder na GitHub (repozytorium) -> zakładka *Actions* -> *Build* -> pobierz artefakt *Skrzynki* (zawiera .jar).

**Wariant B:** zainstaluj JDK 17 i Maven, w folderze projektu wpisz `mvn package`. Plik powstanie w `target/Skrzynki-1.0.jar`.

Wrzuć .jar do `plugins/`, zrestartuj serwer.

## Użycie
- `/skrzynka set <skrzynka>` - patrz na blok (np. beczka/skrzynia) i wpisz
- `/skrzynka give <gracz> <skrzynka> [ilość]` - klucze
- PPM na skrzynce z kluczem - otwiera, LPM - podgląd nagród
- Nagrody i skrzynki edytujesz w `plugins/Skrzynki/config.yml`, potem `/skrzynka reload`
