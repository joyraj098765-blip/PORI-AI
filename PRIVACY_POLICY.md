# PORI AI — Privacy Policy

**Effective date:** 6 December 2026  
**Status:** Privacy notice describing the current Android build. It is not legal advice or a substitute for jurisdiction-specific legal review. Last updated: 6 December 2026.

> **Owner/operator:** CHANDAN SARKER  
> **Privacy contact:** joyraj098765@gmail.com  
> **Address / country of operation:** Not publicly listed; please contact us by email.  
> **Public policy URL:** https://github.com/joyraj098765-blip/PORI-AI/blob/feature/gmail-otp-auth/PRIVACY_POLICY.md

## 1. About this policy

This Privacy Policy explains how PORI AI (the “App”) handles information when you use its Android application, including AI chat, optional personal memory, speech input and spoken replies.

The current build's implementation is described below. Features may change; we will update this policy before enabling materially different data processing.

## 2. Information the current version handles

### A. App session and account identifier
The current app code creates or restores an **anonymous Supabase authentication session**. It uses a randomly assigned account identifier to associate the session and personal memory with this installation. The current app flow does not ask you to enter your name, email address, phone number or password. Gmail OTP sign-in is not enabled in the current Android build. Session tokens are stored using Android Keystore-backed encryption.

If a later version adds email, social sign-in or profile fields, this policy and the in-app disclosures will be updated before that feature is enabled.

### B. Chat messages
When you send a message to PORI AI:
- The app sends up to the latest 20 chat messages, together with the current memory text (if any), to the PORI AI server function hosted by Supabase.
- The server sends the conversation content to the OpenAI API to generate a reply.
- The app keeps up to 300 recent chat messages locally on your device. The local chat-history file is encrypted with AES-GCM using a key protected by Android Keystore.
- The current PORI AI chat function does not itself save a separate server-side chat transcript or provide cross-device chat-history sync.

Do not submit passwords, payment-card details, government ID numbers, or other highly sensitive information unless it is necessary and you understand the risks. Local encryption does not mean that chat content is end-to-end encrypted: messages sent for AI processing are readable by the relevant service providers for processing.

### C. Personal Memory
If you choose to use the Memory feature:
- Memory text can be stored locally in encrypted form on your device.
- The current app also synchronizes Memory to your Supabase account's user metadata so that the AI can use it in later replies.
- Memory is limited by the app to approximately 4,000 characters.
- The app may include this Memory text in a chat request sent to the OpenAI API so the assistant can personalize its response.

You can edit or clear the Memory text in the app and save the blank value to remove the saved Memory content. This does not automatically delete other chat messages.

### D. Microphone and speech input
If you tap the microphone button, PORI AI launches the Android speech-recognition interface. The speech-recognition service available on your device processes the audio and returns recognized text to the app. The service may be provided by Google, the device manufacturer or another provider, depending on your device and settings. That provider's own privacy terms apply to its processing of the audio.

The current app sends the recognized text to the AI service only if you choose to submit it as a chat message. PORI AI's current app code does not upload a raw microphone recording to its own Supabase chat function.

### E. Spoken replies / text-to-speech
In the current build, spoken replies use the Android device's installed Text-to-Speech engine as a fallback. The text is passed to that local Android TTS engine for speech playback. The selected voice and speech processing may depend on your device and installed TTS provider.

A cloud Azure speech function exists in the project but is not currently used by the Android app build; cloud speech synthesis and Azure viseme processing should not be considered active until enabled, tested and this policy is updated.

### F. Technical and diagnostic information
The App and its hosting/provider services necessarily process limited technical information to deliver requests and protect service reliability, such as network request metadata, timestamps, authentication/session identifiers and error information. Supabase and OpenAI may process technical logs under their respective service terms. The current app manifest requests Internet and microphone-related permission, and an Android package-install permission used for app update flows. The current app does not request access to contacts, camera or precise location.

## 3. Why information is used

Information is used only as needed to:
- create and maintain an app session;
- receive and answer your AI chat requests;
- save and retrieve Memory when you choose to use it;
- convert speech to text when you tap the microphone button;
- play spoken replies;
- maintain, secure, troubleshoot and improve the App; and
- comply with applicable legal obligations.

## 4. Service providers and sharing

- **Supabase project region:** the project's primary database and Supabase Auth are hosted in AWS Southeast Asia (Singapore, `ap-southeast-1`). Supabase Edge Functions may execute at global edge locations, and operational logs, telemetry, support records and some service metadata may be processed outside Singapore. Singapore hosting therefore does not mean every processing operation stays in Singapore.
- **OpenAI API:** PORI AI currently calls the Chat Completions API. OpenAI states that API inputs and outputs are not used to train models by default. Under standard API settings, abuse-monitoring logs may include prompts and responses and are generally retained for up to 30 days, unless a longer period is required by law or needed for safety/security. PORI AI has not verified that its OpenAI organization has an approved Zero Data Retention or Modified Abuse Monitoring arrangement, so this policy does not claim that it does.

PORI AI uses the following providers for the current features:
- **Supabase:** authentication/session management, Edge Functions and storage of the Memory value in account user metadata.
- **OpenAI:** processing chat messages and supplied Memory to generate AI responses through the OpenAI API.
- **Android speech-recognition and text-to-speech providers:** speech input and spoken output, depending on the services installed and selected on your device.

We do not sell your chat content or personal information. Information is shared with these providers only as needed to operate the features you request, protect the service, or comply with law. These providers process information under their own terms and privacy policies. Review their current policies before using the relevant features:
- Supabase privacy: https://supabase.com/privacy
- Supabase data residency and transfers: https://supabase.com/legal/privacy-resources/data-residency-and-transfers-faq
- OpenAI API data controls: https://developers.openai.com/api/docs/guides/your-data
- OpenAI privacy policy: https://openai.com/policies/privacy-policy
- Google: https://policies.google.com/privacy

We may disclose information where required by law, to respond to valid legal requests, or to protect users, the App and its rights.

## 5. Storage, security and retention

- **On-device chat history:** up to 300 recent messages are stored encrypted on the device. They remain until you clear the App's data, uninstall the App, or the App replaces/deletes them. Uninstalling or clearing data may make the local history unrecoverable.
- **On-device Memory:** stored encrypted on the device until you clear or replace it, clear app data, or uninstall the App.
- **Supabase Memory:** remains associated with the anonymous account until you clear/replace it or request account/data deletion. Server-side retention and backups are also subject to Supabase's infrastructure and backup schedules.
- **AI provider processing:** chat content and Memory sent to OpenAI are subject to OpenAI's applicable API data-use and retention terms. PORI AI does not control the provider's independent retention periods.
- **Session data and service logs:** retained as needed to maintain the session, security and service operation, and according to provider retention schedules.

We use reasonable technical measures, including HTTPS for network requests and Android Keystore-backed encryption for selected local data. No method of transmission or storage is completely secure. Local chat encryption is not end-to-end encryption and does not encrypt content while it is being processed by AI providers.

## 6. Your choices and privacy requests

You can:
- choose whether to use the microphone feature;
- choose what messages to submit to the AI;
- edit or clear your Memory in the App;
- clear local App data or uninstall the App to remove locally stored app data (this may also remove your local chat history); and
- contact us to request access, correction or deletion of information associated with your session, subject to applicable law and verification.

**In-app account deletion:** Settings → Privacy & Account → “Delete my account and data” starts a deletion request for the currently authenticated Supabase account. The app requires explicit confirmation, then clears its local session, chat-history entry and Memory for that account. If the request fails, contact **joyraj098765@gmail.com**. We aim to respond to verified privacy requests within 30 days, subject to applicable law and information we must retain. Deletion from independent providers and their backups/logs is governed by those providers’ retention terms.

## 7. International processing

Supabase, OpenAI and device speech providers may process information in countries other than the country where you live. Where applicable, we will use appropriate safeguards and comply with applicable data-protection requirements. The exact processing location may depend on provider configuration and your device settings.

## 8. Children

PORI AI is not designed to knowingly collect personal information from children who are below the minimum age permitted to use the service under applicable law. If you believe a child has provided information, contact us at **joyraj098765@gmail.com** so we can review the request.

## 9. Changes to this policy

We may update this policy when the App's features, providers or legal requirements change. We will update the effective date and make the revised policy available at the public policy URL. Material changes will be highlighted in the App where appropriate.

## 10. Contact

For privacy questions or requests, contact:

**PORI AI Privacy Contact**  
**Operator:** CHANDAN SARKER  
**Email:** joyraj098765@gmail.com  
**Address / country:** Not publicly listed; please contact us by email.

---

# PORI AI — গোপনীয়তা নীতি (বাংলা সংস্করণ)

**কার্যকর হওয়ার তারিখ:** ৬ ডিসেম্বর ২০২৬  
**অবস্থা:** বর্তমান Android Build-এর জন্য প্রকাশযোগ্য পণ্য-গোপনীয়তা নোটিশ; স্থানীয় আইন অনুযায়ী আইনগত পর্যালোচনার বিকল্প নয়। সর্বশেষ হালনাগাদ: ৬ ডিসেম্বর ২০২৬।

> **মালিক/পরিচালক:** CHANDAN SARKER  
> **প্রাইভেসি যোগাযোগ:** joyraj098765@gmail.com  
> **ঠিকানা/কার্যক্রমের দেশ:** প্রকাশ্যে দেওয়া হয়নি; ইমেইলে যোগাযোগ করুন।  
> **প্রকাশিত নীতির URL:** https://github.com/joyraj098765-blip/PORI-AI/blob/feature/gmail-otp-auth/PRIVACY_POLICY.md

## ১. এই নীতি সম্পর্কে

এই নীতিতে PORI AI Android অ্যাপ ব্যবহার করার সময় তথ্য কীভাবে ব্যবহৃত হয় তা ব্যাখ্যা করা হয়েছে। এতে AI Chat, ঐচ্ছিক Personal Memory, ভয়েস ইনপুট এবং কণ্ঠে উত্তর দেওয়ার বিষয় অন্তর্ভুক্ত।

নিচের বিবরণ বর্তমান কোডে থাকা ফিচারের ভিত্তিতে লেখা। ভবিষ্যতে নতুন ধরনের তথ্য প্রক্রিয়াকরণ চালু করার আগে নীতি হালনাগাদ করা হবে।

## ২. বর্তমান সংস্করণে কোন তথ্য ব্যবহৃত হয়

### ক. অ্যাপ সেশন ও পরিচিতি
বর্তমান অ্যাপ একটি **Supabase anonymous authentication session** তৈরি বা পুনরুদ্ধার করে। এই সেশনের জন্য একটি স্বয়ংক্রিয় পরিচিতি ব্যবহার করা হয়। বর্তমান অ্যাপ ব্যবহারকারীর নাম, ইমেইল, ফোন নম্বর বা পাসওয়ার্ড চায় না। বর্তমান Android Build-এ Gmail OTP লগইন চালু নেই। সেশন টোকেন Android Keystore-সুরক্ষিত এনক্রিপশনের মাধ্যমে রাখা হয়।

ভবিষ্যতে ইমেইল, সামাজিক লগইন বা প্রোফাইল চালু হলে নীতিটি সে অনুযায়ী আপডেট করা হবে।

### খ. চ্যাটের তথ্য
আপনি PORI AI-কে মেসেজ পাঠালে:
- সর্বশেষ ২০টি চ্যাট মেসেজ এবং থাকলে Memory-এর লেখা Supabase-এ থাকা PORI AI সার্ভার ফাংশনে পাঠানো হয়।
- সার্ভার AI উত্তর তৈরির জন্য কথোপকথনের তথ্য OpenAI API-তে পাঠায়।
- সর্বশেষ ৩০০টি চ্যাট মেসেজ আপনার ফোনে রাখা হয়। এগুলো AES-GCM এনক্রিপশন এবং Android Keystore-সুরক্ষিত কী ব্যবহার করে সংরক্ষিত হয়।
- বর্তমান PORI AI চ্যাট ফাংশন আলাদা সার্ভার-ভিত্তিক চ্যাট ইতিহাস সংরক্ষণ করে না এবং একাধিক ডিভাইসে চ্যাট সিঙ্ক করে না।

পাসওয়ার্ড, ব্যাংক কার্ডের তথ্য, সরকারি পরিচয়পত্র নম্বর বা অতি সংবেদনশীল তথ্য অপ্রয়োজনে পাঠাবেন না। ফোনে এনক্রিপশন থাকলেও AI সেবা প্রদানকারীর কাছে পাঠানো মেসেজ end-to-end encrypted নয়।

### গ. Personal Memory
আপনি Memory ফিচার ব্যবহার করলে:
- Memory ফোনে এনক্রিপ্ট করে রাখা হয়।
- বর্তমান অ্যাপ Memory আপনার Supabase অ্যাকাউন্টের user metadata-তেও সিঙ্ক করে।
- অ্যাপ Memory-র দৈর্ঘ্য সর্বোচ্চ প্রায় ৪,০০০ অক্ষরে সীমাবদ্ধ রাখে।
- AI উত্তর ব্যক্তিগতকরণ করতে Memory চ্যাট অনুরোধের সঙ্গে OpenAI API-তে পাঠানো হতে পারে।

অ্যাপের Memory অংশে লেখা পরিবর্তন বা মুছে ফাঁকা করে Save করলে সংরক্ষিত Memory মুছে দেওয়া যায়। এতে পুরোনো চ্যাট মেসেজ স্বয়ংক্রিয়ভাবে মুছে যায় না।

### ঘ. Microphone ও Speech Input
আপনি মাইক্রোফোন বোতাম চাপলে PORI AI Android-এর speech-recognition ব্যবস্থা চালু করে। আপনার ফোনে থাকা Speech Recognition সেবা অডিও প্রক্রিয়া করে লেখা (transcript) অ্যাপে ফেরত দেয়। এটি Google, ফোন নির্মাতা বা অন্য কোনো সেবা হতে পারে; আপনার ডিভাইস ও সেটিংসের ওপর নির্ভর করে। ওই সেবার অডিও প্রক্রিয়াকরণ তাদের নিজস্ব গোপনীয়তা নীতির অধীন।

আপনি স্বীকৃত লেখাটি চ্যাট হিসেবে Submit করলেই তা AI সেবায় পাঠানো হয়। বর্তমান PORI AI অ্যাপ নিজস্ব Supabase চ্যাট ফাংশনে সরাসরি কাঁচা মাইক্রোফোন রেকর্ডিং আপলোড করে না।

### ঙ. কণ্ঠে উত্তর / Text-to-Speech
বর্তমান Build-এ উত্তর শোনানোর জন্য ফোনে ইনস্টল করা Android Text-to-Speech ইঞ্জিন ব্যবহার করা হয়। লেখা ফোনের TTS ইঞ্জিনে পাঠানো হয়। কোন কণ্ঠ পাওয়া যাবে তা ডিভাইস ও ইনস্টল করা TTS প্রদানকারীর ওপর নির্ভর করতে পারে।

প্রকল্পে Azure cloud speech ফাংশনের কোড থাকলেও বর্তমান Android Build সেটি ব্যবহার করছে না। ভবিষ্যতে Cloud Speech চালু ও পরীক্ষা করা হলে এই নীতি আপডেট করা হবে।

### চ. প্রযুক্তিগত ও ত্রুটি-সংক্রান্ত তথ্য
অ্যাপ ও সেবা প্রদানকারীরা অনুরোধ চালানো, নিরাপত্তা ও নির্ভরযোগ্যতার জন্য প্রয়োজনীয় সীমিত প্রযুক্তিগত তথ্য প্রক্রিয়া করতে পারে—যেমন নেটওয়ার্ক অনুরোধের তথ্য, সময়, সেশন পরিচিতি এবং ত্রুটির তথ্য। Supabase ও OpenAI তাদের সেবার শর্ত অনুযায়ী প্রযুক্তিগত লগ প্রক্রিয়া করতে পারে। বর্তমান অ্যাপের Manifest-এ ইন্টারনেট ও মাইক্রোফোন-সম্পর্কিত অনুমতি এবং অ্যাপ আপডেটের জন্য প্যাকেজ ইনস্টল অনুমতি আছে। বর্তমান অ্যাপ Contacts, Camera বা Precise Location অ্যাক্সেস চায় না।

## ৩. তথ্য ব্যবহারের উদ্দেশ্য

তথ্য ব্যবহার করা হয়:
- অ্যাপ সেশন তৈরি ও বজায় রাখতে;
- AI চ্যাট গ্রহণ ও উত্তর দিতে;
- আপনার পছন্দে Memory সংরক্ষণ ও পুনরুদ্ধার করতে;
- মাইক্রোফোন বোতাম চাপলে Speech-to-Text করতে;
- কণ্ঠে উত্তর শোনাতে;
- অ্যাপ পরিচালনা, নিরাপত্তা, ত্রুটি সমাধান ও উন্নত করতে; এবং
- প্রযোজ্য আইন মেনে চলতে।

## ৪. সেবা প্রদানকারী ও তথ্য শেয়ার

- **Supabase প্রকল্পের অঞ্চল:** প্রকল্পের মূল Database ও Supabase Auth AWS Southeast Asia (Singapore, `ap-southeast-1`) অঞ্চলে হোস্ট করা। Supabase Edge Functions ব্যবহারকারীর কাছাকাছি বৈশ্বিক Edge Location-এ চলতে পারে; অপারেশনাল লগ, টেলিমেট্রি, সাপোর্ট রেকর্ড ও কিছু সার্ভিস মেটাডেটা সিঙ্গাপুরের বাইরেও প্রক্রিয়া হতে পারে। তাই সিঙ্গাপুরে হোস্টিং মানেই সব ধরনের প্রক্রিয়াকরণ সিঙ্গাপুরেই হয়—এমন নয়।
- **OpenAI API:** PORI AI বর্তমানে Chat Completions API ব্যবহার করে। OpenAI জানায়, API-তে পাঠানো তথ্য ডিফল্টভাবে মডেল প্রশিক্ষণে ব্যবহার করা হয় না। সাধারণ API সেটিংসে abuse-monitoring লগে prompt ও response থাকতে পারে এবং সাধারণত সর্বোচ্চ ৩০ দিন রাখা হয়; আইন বা নিরাপত্তার প্রয়োজনে বেশি সময় লাগতে পারে। PORI AI-এর OpenAI সংস্থায় Zero Data Retention বা Modified Abuse Monitoring অনুমোদিত আছে কি না আমরা যাচাই করতে পারিনি; তাই এই নীতিতে এমন সুবিধা চালু আছে বলে দাবি করা হচ্ছে না।

বর্তমান ফিচারের জন্য PORI AI ব্যবহার করে:
- **Supabase:** Authentication/Session, Edge Functions এবং অ্যাকাউন্টের user metadata-তে Memory সংরক্ষণ।
- **OpenAI:** OpenAI API-এর মাধ্যমে চ্যাট ও Memory প্রক্রিয়া করে AI উত্তর তৈরি।
- **Android Speech Recognition ও Text-to-Speech প্রদানকারী:** আপনার ফোনে থাকা সেবার ওপর নির্ভর করে ভয়েস ইনপুট ও কণ্ঠে উত্তর।

আমরা আপনার চ্যাট বা ব্যক্তিগত তথ্য বিক্রি করি না। ফিচার চালাতে, নিরাপত্তা বজায় রাখতে বা আইন মানতে প্রয়োজন হলেই সংশ্লিষ্ট সেবা প্রদানকারীর সঙ্গে তথ্য শেয়ার হয়। তাদের নিজস্ব গোপনীয়তা নীতি ও সেবার শর্ত প্রযোজ্য:
- Supabase: https://supabase.com/privacy
- OpenAI: https://openai.com/policies/privacy-policy
- Google: https://policies.google.com/privacy

আইনগত বাধ্যবাধকতা বা বৈধ অনুরোধ থাকলে, অথবা ব্যবহারকারী ও অ্যাপের নিরাপত্তা রক্ষার প্রয়োজনে তথ্য প্রকাশ করা হতে পারে।

## ৫. তথ্য সংরক্ষণ, নিরাপত্তা ও মেয়াদ

- **ফোনে চ্যাট:** সর্বশেষ ৩০০টি মেসেজ এনক্রিপ্ট করে রাখা হয়। আপনি অ্যাপের ডেটা মুছলে, অ্যাপ আনইনস্টল করলে অথবা অ্যাপ পুরোনো তথ্য বদলে/মুছে দিলে তা সরানো হতে পারে। আনইনস্টল বা ডেটা মুছলে স্থানীয় চ্যাট ফেরত পাওয়া নাও যেতে পারে।
- **ফোনে Memory:** পরিবর্তন বা মুছে ফেলা, অ্যাপ ডেটা মুছা বা আনইনস্টল না করা পর্যন্ত এনক্রিপ্ট করে থাকে।
- **Supabase Memory:** Memory মুছে/পরিবর্তন করা বা অ্যাকাউন্ট/তথ্য মুছে ফেলার অনুরোধ না করা পর্যন্ত anonymous account-এর সঙ্গে যুক্ত থাকে। সার্ভার ও ব্যাকআপের মেয়াদ Supabase-এর অবকাঠামো ও ব্যাকআপ নীতির অধীন।
- **AI Provider:** OpenAI-তে পাঠানো চ্যাট ও Memory OpenAI-এর প্রযোজ্য API ডেটা ব্যবহার ও সংরক্ষণ নীতির অধীন। তাদের নিজস্ব সংরক্ষণ মেয়াদ PORI AI নিয়ন্ত্রণ করে না।
- **সেশন ও সার্ভিস লগ:** সেশন পরিচালনা, নিরাপত্তা ও সেবা চালানোর প্রয়োজন অনুযায়ী এবং প্রদানকারীর নিয়ম অনুসারে রাখা হয়।

নেটওয়ার্ক অনুরোধে HTTPS এবং নির্বাচিত স্থানীয় তথ্যের জন্য Android Keystore-সুরক্ষিত এনক্রিপশনসহ যুক্তিসঙ্গত প্রযুক্তিগত ব্যবস্থা ব্যবহার করা হয়। কোনো পদ্ধতিই শতভাগ নিরাপত্তা নিশ্চিত করতে পারে না। ফোনে চ্যাট এনক্রিপ্ট করা হলেও AI প্রদানকারীর কাছে প্রক্রিয়াকরণের সময় তা end-to-end encrypted নয়।

## ৬. আপনার নিয়ন্ত্রণ ও গোপনীয়তা-সংক্রান্ত অনুরোধ

আপনি:
- মাইক্রোফোন ব্যবহার করবেন কি না তা বেছে নিতে পারেন;
- AI-তে কোন মেসেজ পাঠাবেন তা বেছে নিতে পারেন;
- অ্যাপের Memory পরিবর্তন বা মুছতে পারেন;
- অ্যাপের ডেটা মুছতে বা অ্যাপ আনইনস্টল করে স্থানীয় তথ্য সরাতে পারেন; এবং
- আইন অনুযায়ী নিজের তথ্য দেখা, সংশোধন বা মুছে ফেলার অনুরোধ করতে পারেন।

**অ্যাপের ভেতর অ্যাকাউন্ট মুছে ফেলা:** Settings → Privacy & Account → “আমার অ্যাকাউন্ট ও তথ্য মুছে ফেলুন” থেকে বর্তমানে লগইন করা Supabase অ্যাকাউন্ট মুছে ফেলার অনুরোধ করা যায়। স্পষ্ট নিশ্চিতকরণের পর অ্যাপ ওই অ্যাকাউন্টের স্থানীয় সেশন, চ্যাট-ইতিহাসের এন্ট্রি এবং Memory পরিষ্কার করে। অনুরোধ ব্যর্থ হলে **joyraj098765@gmail.com**-এ যোগাযোগ করুন। যাচাইকৃত গোপনীয়তা-অনুরোধের জবাব ৩০ দিনের মধ্যে দেওয়ার লক্ষ্য রাখা হয়; আইনগত বাধ্যবাধকতা এবং সেবা প্রদানকারীদের নিজস্ব retention/backup নিয়ম প্রযোজ্য।

## ৭. আন্তর্জাতিক তথ্য প্রক্রিয়াকরণ

Supabase, OpenAI এবং ফোনের Speech সেবা আপনার বসবাসের দেশের বাইরে তথ্য প্রক্রিয়া করতে পারে। প্রযোজ্য ক্ষেত্রে উপযুক্ত সুরক্ষা ব্যবস্থা ও তথ্য-সুরক্ষা আইন অনুসরণ করা হবে। সঠিক প্রক্রিয়াকরণ স্থান প্রদানকারীর কনফিগারেশন ও ডিভাইসের সেটিংসের ওপর নির্ভর করতে পারে।

## ৮. শিশুদের গোপনীয়তা

প্রযোজ্য আইন অনুযায়ী সেবা ব্যবহারের ন্যূনতম বয়সের নিচে শিশুদের ব্যক্তিগত তথ্য জেনে-শুনে সংগ্রহ করার জন্য PORI AI তৈরি করা হয়নি। কোনো শিশু তথ্য দিয়ে থাকলে **joyraj098765@gmail.com**-এ যোগাযোগ করুন।

## ৯. নীতির পরিবর্তন

অ্যাপের ফিচার, সেবা প্রদানকারী বা আইনি প্রয়োজন বদলালে এই নীতি আপডেট করা হতে পারে। তখন কার্যকর হওয়ার তারিখ ও প্রকাশিত URL হালনাগাদ করা হবে। গুরুত্বপূর্ণ পরিবর্তন হলে অ্যাপের মধ্যে জানানো হবে।

## ১০. যোগাযোগ

গোপনীয়তা-সংক্রান্ত প্রশ্ন বা অনুরোধের জন্য:

**PORI AI Privacy Contact**  
**পরিচালক:** CHANDAN SARKER  
**ইমেইল:** joyraj098765@gmail.com  
**ঠিকানা/দেশ:** প্রকাশ্যে দেওয়া হয়নি; ইমেইলে যোগাযোগ করুন।

---

## Launch checklist — complete before publishing

- Replace every bracketed placeholder with the owner's verified legal details and a monitored privacy email.
- Confirm the live Android build still uses anonymous Supabase auth, local TTS and the described speech-recognition flow.
- Account deletion UI and server endpoint are implemented; complete an on-device test before general release.
- Confirm provider settings, processing regions, retention and applicable data-processing terms for Supabase and OpenAI.
- Public HTTPS policy URL is linked in app Settings; the app owner must enter the same URL in Google Play Console.
- Review this draft against the laws that apply to the operator and users, including Saudi Arabia's Personal Data Protection Law where applicable.
