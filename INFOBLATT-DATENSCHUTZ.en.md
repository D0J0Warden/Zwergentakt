# Information sheet: Access and transfer

Who can see your data and which way it travels. The app shows the same text under “More”, “Access and transfer”. As of version 6.0.34.

[Deutsche Fassung](INFOBLATT-DATENSCHUTZ.md)

## Who has access?

### 📱 Entries on your device

They are in the app’s protected storage. There is no Zwergentakt server, and the developer receives no entries.

### 👨‍👩‍👧 The family file

It can only be read by someone who has the file and a valid code. Each person has their own. The invitation code works once, then the phone gets a new one. Google Drive or another storage only sees an encrypted file (AES-256) with name, size and time.

### 👥 Roles

The role decides what someone may see and change. Each person has their own key, and every phone checks who a change comes from. Areas someone should not see are unreadable for that person in the file. This applies as soon as all phones have version 6.0.32 or later. Anyone who leaves the family can no longer read anything new, but keeps what was already on their phone.

### 🧸 Babysitter and care

They only get the extract you choose, either as an encrypted QR code or via a separate file. Only the phone whose key you scanned beforehand can open the QR code. It does not let them open your family file. Without a file, the details stay on the other phone until they are removed there after the return.

### 💾 Backups

A backup is opened by your password or recovery code, without a password by your own code. If you have neither password nor family, any Zwergentakt app can open it. An organisation is therefore only included in backups with a password.

## When you remove someone

### 🚪 What ends right away

At the next sync the app rewrites the file. The person’s code no longer fits, and their phone says that it no longer has access. Open invitations expire.

### 🔁 New codes for everyone else

Someone with technical knowledge who was part of the family could have noted the others’ codes. That is why every phone from version 6.0 gets a new one by itself at the next sync. This is only complete once all phones have synced.

### 📦 What the person keeps

What is already on their phone stays there. Older versions of the file and earlier backups they still have can still be opened. No app can take that back. Only children from childcare and the data of an organisation with a shared file are removed there by the app at the next sync.

### ✅ What you should do yourself

1. Remove the person’s access to the file in Google Drive (for example). As long as they have it, they could delete or overwrite the file and download older versions.
2. Open Zwergentakt once with internet on all other phones.
3. Send open invitations again.

Do the same if a phone is lost.

## Which way does the data travel?

### ☁️ Within the family

Phone, encrypted file, phone. The transport is done by the storage you choose, for example Google Drive. Without a family, nothing is transferred.

### 📲 With nursery, school and club (Beta)

By default only as an encrypted QR code from screen to camera. Someone who just photographs the code cannot read it. It can be read by the organisation whose connection code you scanned. The details are then on their devices. These also sync by QR code, directly on the same Wi-Fi or through their own encrypted file. A removed device can no longer read new states, but without a shared file it keeps what is already on it. You ask for deletion in the app, the organisation has to delete. If it is too much for one QR code, the code connects the two Android devices directly over Wi-Fi, just as encrypted and without internet.

### 📮 Mail from home (optional)

If an organisation offers this and you agree, the same encrypted letters also travel through its own cloud, a direct line to its device or its Matrix server. Zwergentakt runs none of these. The provider sees when something arrives and how big it is, but never the content.

### ✈️ What you send yourself

Reports, tables, cards and messages go unencrypted to the app or place you choose.

### 🌐 Other connections

YouTube, speech recognition, source checks and updates talk to their providers, but without your entries. When you speak, your voice may go to the speech recognition provider. Details are in the privacy policy.

## Data protection in your organisation

### 🏛️ Who is responsible

Your organisation, for nurseries and schools usually the governing body. The app’s developer receives no data. Before using it, clarify things with management, the governing body and the data protection officer, including whether a data protection impact assessment is needed.

### 📝 Inform the families

Tell the families beforehand who receives the details, what for and for how long. Taking part is voluntary, paper must remain possible. Clarify the legal basis for health details, depending on your governing body you need explicit consent.

### 🔎 Only what is needed

Only ask for details you really need. Give each person in the team only the rights they need for their work.

### 📱 The organisation’s own devices

Do not use private phones. Protect the devices with a screen lock and Zwergentakt also with the parental lock.

### 🔳 Leanest without a file

If you sync by QR code or directly on the same Wi-Fi, everything stays on your devices. A shared file is stored encrypted with the provider you choose. Clarify whether you need a data processing agreement with them.

### 📮 Mail from home

Stays off until you switch it on. Your cloud or Matrix server sees time, size and sender address, but no content. Only use providers you have a contract with, and mention this way in your information for families.

### 🗑️ Delete

Delete children who no longer attend and finished documents. They do not go to the bin and also disappear from the other devices at the next sync. After a year without new details, the app asks.

### 💾 Backups

Your organisation is only included in backups with their own password. It is never in the readable copy.

### 🚨 If a device is lost

Remove it from the team and tell your organisation’s management at once. A report to the data protection authority may be needed within 72 hours. The lost device keeps your organisation’s current key. Take a new one afterwards, the app asks when you remove the device. Families then scan your connection code once more.

These notes do not replace legal advice. Sources (German): [Datenschutz in Kindertageseinrichtungen, Datenschutzaufsicht Thüringen](https://tlfdi.de/fileadmin/tlfdi/datenschutz/Kinder_Kita/Datenschutz-in-Kindertageseinrichtungen.PDF), [Orientierungshilfe für Kitas, Datenschutzaufsicht Rheinland-Pfalz](https://www.datenschutz.rlp.de/fileadmin/datenschutz/Dokumente/Orientierungshilfen/Orientierungshilfe_fuer_Kitas_zur_DS-GVO.pdf), [Leitfaden Kita-App, Landeskirche Hannovers](https://www.landeskirche-hannovers.de/damfiles/default/landeskirche/landeskirchenamt-dokumente/abteilung-7/datenschutz/Leitfaden-zur-Einf-hrung-einer-Kita-App-in-Kindertagesst-tten--2024-.pdf-18c36d014acbb2395ca1bcd7501f028d.pdf). Depending on the governing body, further rules apply, for example church law.

## Read more

- [Privacy policy](PRIVACY.en.md)
- Example Google Drive: [stop sharing](https://support.google.com/drive/answer/2494893), [older versions of a file](https://support.google.com/drive/answer/2409045)
