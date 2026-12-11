# Nuuge1

App Android ah (Kotlin + Jetpack Compose) oo sariflayaasha SLSh → USD lagu maamulo: Telesom ZAAD iyo Somtel eDahab.

## Xaaladda hadda
- Logic-ga jaranjarada lacagta waxaa lagu daray tijaabooyin kor-u-kac iyo hoos-u-dhac ilaa xadka 1,000/100,000.
- Android APK-ga: **build iyo tijaabo telefoon dhab ah weli lama xaqiijin**; samee build-ka Android Studio ama GitHub Actions ka hor isticmaalka lacag dhab ah.

## Sida APK loo helo
**Android Studio:** Open > dooro folder-ka `Nuuge1` > sug sync > Build > Build APK(s).
APK: `app/build/outputs/apk/debug/app-debug.apk`

**GitHub (computer la'aan):** repo cusub (private) ku shub dhammaan faylasha, oo ay ku jirto `.github`.
Actions > Build APK > markuu cagaar noqdo ka soo deji `nuuge1-apk`.

Haddii build-ku fashilmo, ii soo dir qoraalka khaladka.

## Marka ugu horreysa
1. Settings > Bixi oggolaanshaha.
2. Daar Accessibility "Nuuge1: akhriska jawaabta USSD" (APK Telegram ka yimid: App info > ⋮ > Allow restricted settings).
3. Telesom/Somtel > Settings: **hubi format-ka USSD** oo xaqiiji.
4. Ku bilow lacag aad u yar iyo hal number oo aad taqaanno.

## Waxyaabaha Android/shirkaddu xaddidaan
- Kordhinta otomaatiga ah (marka ay shidan tahay): 1,000 → 10,000 → 20,000 → 40,000 → 60,000 → 80,000 → 100,000. Guul kasta hal tallaabo ayuu kor u qaadaa; No Funds hal tallaabo ayuu hoos ugu soo celiyaa. 1,000 waa xadka hoose; haddii 1,000 la waayo number-ka wareeggaas waa laga gudbaa, balse liiska wuu ku sii jiraa.
- Habka USSD: marka user-ku Start riixo, code-ka ayuu garaacaa, PIN-ka geliyaa oo Send riixaa. OK waxaa si otomaatig ah loo riixaa oo keliya marka daaqadda xaqiijintu si cad u muujiso number-ka iyo lacagta hadda socota. Natiijada transaction-ka waa la akhriyaa ka hor inta aan number-ka xiga la bilaabin.
- Wuu istaagaa: PIN khaldan, jawaab aan la aqoonsan (60 ilbiriqsi), Daily Limit, ama JOOJI.
- Qaar shirkadaha (tusaale Somtel eDahab) marka code-ku dhammaado waxay marka hore soo bandhigaan
  daaqad "Rate/Amount ... 9 Next ... Send" ah, oo aan ahayn mid PIN weydiinaysa. Settings > "Qaabka
  daaqadda" ayaad ka dooraneysaa:
  - **Option 1** (default): PIN-ka si toos ah ayaa daaqaddaas loo geliyaa.
  - **Option 2**: "9" ayaa marka hore la geliyaa, kadibna PIN-ka daaqadda xigta.
  Haddii Option 1 jawaab aan la aqoonsan keeno (Review, 60 ilbiriqsi), app-ku si toos ah ayuu mar
  dambe ugu beddelayaa Option 2 — number-ka la sugayay waxba lagama dib-dirin, waa la eegaa gacanta.
- PIN-ka waa la xasuustaa: waa la qarxiyaa (AES-GCM, fure Android Keystore) ma aha plain text. Start/Stop ayaa jira; jaranjarada lacagtu waxay leedahay xad go'an oo 100,000 SLSh.
- `sendUssdRequest` lama isticmaalo (ma taageero PIN iyo menu dhowr tallaabo ah).
- Akhriska jawaabta wuxuu ku xiran yahay daaqadda USSD ee telefoonka; haddii uu fashilmo gacanta ku xalli.
- Habka otomaatiga ah Foreground Service ayuu leeyahay; telefoono qaar weli way joojin karaan (fur Battery settings). Stop Time waxaa lagu hubiyaa alarm iyo marka app-ka la furo.
- Restart kadib xogtu way badbaaddaa, habka otomaatiga ahna adiga ayaa dib u bilaabaya (PIN).

## Weli lama sameyn
- Database tests-ka `app/src/androidTest` waa qoran yihiin, weli lama orin (`./gradlew connectedDebugAndroidTest`).
- Tijaabada telefoon dhab ah (ZAAD, eDahab, single/dual SIM, shaashad quful, restart).

## Parser-ka
- Guul iyo No Funds (eDahab): waxaa lagu tijaabiyay fariimo dhab ah.
- `ma shaqaynayo` / `lama taageero`: Unwork. `laguma guulaysan` oo sabab aan la aqoonsan leh: Review (ku dar eray Unwork ah Settings > Erayada jawaabaha).
- PIN khaldan: number-ka waxba lagama beddelo, adeegga ayaa istaagaya.
- ZAAD: fariimo dhab ah weli lama hayo. Wixii aan la aqoonsan waxay aadaan Review.

USSD eDahab: `*119*{number}*{amount}#`, number-ku wuxuu ku bilaabmaa 65 hal mar (haddii uu horay u lahaa, lama dhexeeyo).

`nuge-debug.keystore` waa fure tijaabo oo keliya. Repo-ga ha dadweyneyn.
