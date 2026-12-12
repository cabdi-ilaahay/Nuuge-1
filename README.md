# Nuuge1

App Android ah (Kotlin + Jetpack Compose) oo sariflayaasha SLSh → USD lagu maamulo: Telesom ZAAD iyo Somtel eDahab.

## Xaaladda hadda
- Logic-ga jaranjarada lacagta waxaa lagu daray tijaabooyin kor-u-kac iyo hoos-u-dhac ilaa xadka 10,000/100,000.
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
- Kordhinta otomaatiga ah (marka ay shidan tahay): 10,000 → 20,000 → 40,000 → 60,000 → 80,000 → 100,000. Guul kasta hal tallaabo ayuu kor u qaadaa; No Funds (ka sarreysa 10,000) wuxuu ku celiyaa 10,000. Haddii 10,000 la waayo number-ka wareeggaas waa laga gudbaa, balse liiska wuu ku sii jiraa.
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

## Isbeddelada cusub
- **Xannibaad** ("Loo diriha waa laga xannibay lacag dirista iyo helida"): number-ka Unwork looma beddelo, liiska wuu ku sii jiraa, app-ku ma istaago, number kale ayuu u gudbaa.
- **Error 546** ("Please try after some time"): app-ku ma istaago; OK ayuu si otomaatig ah u riixaa oo sugitaan la'aan number-ka xiga ayuu u gudbaa.
- **Xadka ugu badan**: Service > Kordhinta lacagta > "Xadka ugu badan (SLSh)". Default 100,000; ugu badnaan 1,000,000. Jaranjarada (guul = hal tallaabo kor, No Funds = ku noqo 10,000) sidii hore ayay u shaqaysaa.

## Subscription + Admin (v2.0)
Laba qorshe: **Maalin $1** (24 saac oo buuxda) iyo **Usbuuc $4.99** (7 maalmood). Qiimayaasha admin ayaa ka beddeli kara.

### Akoonka user-ka (Google la'aan)
- Marka app-ka la furo: **Bilow** -> app-ku si toos ah ayuu u sameeyaa **ID 4-digit** iyo **PIN 4-digit** (waxba lama qoro). Waxaa la tusayaa hal mar, waxaana ku jira Home > Akoonkaaga.
- Ka bax kadib ama telefoon cusub: **Waxaan haystaa ID iyo PIN** -> geli ID + PIN, subscription-kiisii wuu sii jiraa.
- Gudaha: Firebase Email/Password oo email sir ah (`u<ID>@nuuge1.app`) iyo password `nuuge<PIN>`. Haddii 9,000 ID oo 4-digit ah la isticmaalo, kuwa cusub waa 5-digit.
- PIN-ka waxaa lagu keydiyaa user doc-ga si admin-ku ugu caawiyo qofka PIN-ka ilaawa (Admin > Users).

### Waqtiga subscription-ka
- Waqtigu wuxuu ka bilaabmaa marka admin-ku **Approve** gareeyo, user kasta si gaar ah (`subFrom` / `subUntil`).
- Home iyo Subscription waxay tusaan **maalmaha + saacadaha + daqiiqadaha hadhay** iyo progress bar; 24 saac ka hor waxaa muuqda digniin.
- App-ku **marna ma xidhmo ka hor inta waqtigu dhammaanin** (Internet la'aan ma jiro xad 72 saac ah). Waxaa xidha oo kaliya: waqtigu dhab ahaan dhammaado, admin Block, ama "Jooji app-ka".
- Waqtiga waxaa lagu xisaabiyaa saacadda server-ka (lastSeen), sidaa darteed beddelka saacadda telefoonka waxba ma tarto.

### Lacag bixinta iyo approve
Dooro qorshe -> Zaad/eDahab -> USSD (qofka ayaa PIN geliya) -> app-ku akhriyaa fariinta -> user-ku wuxuu arkaa **"Process-ku waa guuleystay"** -> admin-ka waxay ugu muuqataa **Paying** (waqtiga dhabta ah) -> **Approve** -> subscription-ka user-ka **isla markiiba** ayuu furmaa (listener, refresh looma baahna).

### Admin (qarsoon)
- Ku gal: bogga login-ka, **7 jeer taabo summada "N"**, geli password-ka admin-ka.
- Dashboard: Paying (live) / Failed / Approved / Users (ID, PIN, waqtiga hadhay) / Dakhliga / Settings (number, code, qiimaha, jooji app-ka).
- Firestore collections: `nuuge_users`, `nuuge_payments`, `nuuge_config` (kuwa AutoHelp lama taaban). Ku dheji `firestore.rules`.

### Setup (loo baahan yahay hal mar)
1. Firebase Console > Add Android app: package **`com.xamse.nuuge1`** (project-ka AutoHelp `autohelp-15f8f` ama mid cusub). Soo deji `google-services.json`, geli `app/google-services.json`. **SHA-1 lagama baahna** (Google Sign-In waa laga saaray).
2. Authentication > Sign-in method > daar **Email/Password**.
3. Authentication > Users > **Add user**: email **`admin@nuuge1.app`** + password adag (samee MARKA HORE, ka hor intaan app-ka la qaybin).
4. Firestore > Rules > ku dheji `firestore.rules` > Publish.
- `google-services.json` la'aan: app-ku wuu build-gareynayaa oo bilaash ayuu u shaqeynayaa (Home waxay tusaysaa digniin).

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
