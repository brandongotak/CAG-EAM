# CAG-EAM Privacy Policy

Last updated: December 23, 2026

CAG-EAM is an app for sending and receiving Emergency Action Messages (EAMs), short status reports, within a private group. This policy explains what information the iPhone and iPad app handles, where it goes, and what you can do about it.

## Summary

- There are no accounts, no ads, no analytics and no tracking.
- The app sends information off your device only when you join a group or send an EAM.
- Your location, contacts and camera are used on your device. Your location leaves the device only if you put it in an EAM and send it.
- Nothing is sold or shared for advertising.

## Information the app sends to the CAG-EAM server

When you join a group over the internet, and while you remain a member, the CAG-EAM server stores:

- **The name you enter when you join** (usually a callsign). Other members of your groups see this name on the EAMs you send.
- **A push notification token** for your device, so the server can alert you to new EAMs.
- **Which groups your device belongs to**, and when it joined.
- **Your device type** (iOS or Android) and the times your device registered and last contacted the server.
- **The EAMs you send to a group.** An EAM contains whatever you put in the form: callsign, location, group size, the six status lines and your comms methods. It is delivered to every member of that group.

The server does not ask for your real name, email address, phone number or Apple ID. It does not receive your contacts, your location (other than what you type or fill into an EAM), or anything from your camera.

## Information that stays on your device

- **Location.** With your permission, the app reads your position to show it on the Send tab, on the compass and on the map. It is added to an EAM only when you tap Fill Location or type it yourself.
- **Contacts.** The SMS contacts and groups you add or import are stored only on your device. Importing contacts, or picking someone to text on the Send screen, uses Apple's contact picker, so the app sees only the contacts you select.
- **Camera.** The camera is used only to scan a group's invite QR code. No pictures or video are saved or sent.
- **Messages.** The EAMs you have sent and received, and your settings, are stored on your device. Deleting the app deletes them.

## Other ways an EAM can leave your device

- **Text message.** If you send an EAM by SMS, the app opens Apple's Messages sheet and you send it yourself. It travels through Apple and your mobile carrier like any other text, to the people you addressed.
- **Meshtastic radio.** If you send an EAM over a Meshtastic radio, it is broadcast by radio on the channel you chose. Anyone in range whose radio is on that channel with the same settings can receive it.

## Other companies involved

- **Cloudflare** hosts the CAG-EAM server and its database. Like any web host, it processes the network requests your device makes, which include your IP address.
- **Google (Firebase Cloud Messaging) and Apple (Apple Push Notification service)** deliver push notifications. A notification carries the sender's name and EAM number and, when it is small enough, the text of the EAM. The app includes Google's Firebase Messaging library for this purpose only; Firebase Analytics is switched off.
- **Apple Maps** draws the map and may receive the area you are viewing.

These companies handle the information under their own privacy policies. We do not give your information to anyone else.

## How long information is kept

- EAMs sent to a group stay on the server so that members can fetch them later. They are not deleted automatically.
- When you leave a group in the app, the server removes your membership in it and you stop receiving its EAMs.
- When a device is removed from the server, its push token and memberships are deleted. The name is kept so that EAMs it already sent still show who sent them.

## Your choices

- You can refuse location, camera, Bluetooth or notification permission, or change them later in the Settings app. The rest of the app keeps working.
- You can leave a group at any time from the app's Settings tab.
- To have your device removed from the server, or to ask for EAMs you sent to be deleted, use the contact below.

## Children

CAG-EAM is not directed at children under 13, and we do not knowingly collect information from them.

## Changes

If this policy changes, the new version will be posted at this address with a new date.

## Contact

Questions and removal requests: open an issue at <https://github.com/brandongotak/CAG-EAM/issues>.
