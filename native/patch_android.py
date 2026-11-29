import re, shutil, pathlib

root = pathlib.Path("android/app/src/main")
pkg = root / "java/com/samarid/shotmark"
pkg.mkdir(parents=True, exist_ok=True)
for f in pathlib.Path("native/java").glob("*.java"):
    shutil.copy(f, pkg / f.name)

xml = root / "res/xml"
xml.mkdir(parents=True, exist_ok=True)
for f in pathlib.Path("native/res/xml").glob("*.xml"):
    shutil.copy(f, xml / f.name)

SERVICES = """
        <service
            android:name=".AssistInteractionService"
            android:exported="true"
            android:permission="android.permission.BIND_VOICE_INTERACTION">
            <meta-data android:name="android.voice_interaction" android:resource="@xml/assistant" />
            <intent-filter>
                <action android:name="android.service.voice.VoiceInteractionService" />
            </intent-filter>
        </service>
        <service
            android:name=".AssistSessionService"
            android:exported="true"
            android:permission="android.permission.BIND_VOICE_INTERACTION" />
        <service
            android:name=".AssistRecognitionService"
            android:exported="true">
            <meta-data android:name="android.speech" android:resource="@xml/recognition" />
            <intent-filter>
                <action android:name="android.speech.RecognitionService" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </service>
"""

manifest = root / "AndroidManifest.xml"
text = manifest.read_text()
if "AssistInteractionService" not in text:
    text = text.replace("</application>", SERVICES + "    </application>")
    manifest.write_text(text)

# Saving to Pictures via MediaStore without extra permissions needs Android 10+
v = pathlib.Path("android/variables.gradle")
s = v.read_text()
s = re.sub(r"minSdkVersion = \d+", "minSdkVersion = 29", s)
v.write_text(s)
print("Patched Android project")
