import re, shutil, pathlib

root = pathlib.Path("android/app/src/main")
res = root / "res"

# 1. Java sources
pkg = root / "java/com/samarid/shotmark"
pkg.mkdir(parents=True, exist_ok=True)
for f in pathlib.Path("native/java").glob("*.java"):
    shutil.copy(f, pkg / f.name)

# 2. Remove Capacitor's default splash images (we use native/res/drawable/splash.xml)
for f in list(res.glob("drawable*/splash.png")):
    f.unlink()

# 3. Resources: xml, drawable, drawable-v24, values, values-v31 ...
for d in pathlib.Path("native/res").iterdir():
    if d.is_dir():
        dest = res / d.name
        dest.mkdir(parents=True, exist_ok=True)
        for f in d.iterdir():
            if f.is_file():
                shutil.copy(f, dest / f.name)

# 4. Manifest services
EDIT_FILTERS = """
            <intent-filter>
                <action android:name="android.intent.action.EDIT" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="image/*" />
            </intent-filter>
            <intent-filter>
                <action android:name="android.intent.action.SEND" />
                <category android:name="android.intent.category.DEFAULT" />
                <data android:mimeType="image/*" />
            </intent-filter>
        """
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
        <service
            android:name=".ShotButtonService"
            android:label="ShotMark button"
            android:exported="true"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data android:name="android.accessibilityservice" android:resource="@xml/shot_button" />
        </service>
"""
manifest = root / "AndroidManifest.xml"
text = manifest.read_text()
if "AssistInteractionService" not in text:
    text = text.replace("</application>", SERVICES + "    </application>")
    text = text.replace("</activity>", EDIT_FILTERS + "</activity>", 1)
    manifest.write_text(text)

# 5. minSdk 29 (MediaStore saving without storage permission)
v = pathlib.Path("android/variables.gradle")
v.write_text(re.sub(r"minSdkVersion = \d+", "minSdkVersion = 29", v.read_text()))

print("Patched Android project")
