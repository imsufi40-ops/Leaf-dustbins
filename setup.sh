set -e
mkdir -p www
cp index.html www/index.html
npx cap add android
npx cap sync android

pip install --break-system-packages pillow || pip install pillow
python3 - <<'PY'
import re,os
from PIL import Image
# ---- Icon: write PNG launcher icons directly, drop default adaptive icon ----
src=Image.open('icon.png').convert('RGBA')
res='android/app/src/main/res'
for d,sz in {'mdpi':48,'hdpi':72,'xhdpi':96,'xxhdpi':144,'xxxhdpi':192}.items():
    folder=f'{res}/mipmap-{d}'
    os.makedirs(folder,exist_ok=True)
    im=src.resize((sz,sz),Image.LANCZOS)
    for n in ('ic_launcher.png','ic_launcher_round.png','ic_launcher_foreground.png'):
        im.save(f'{folder}/{n}')
import shutil
shutil.rmtree(f'{res}/mipmap-anydpi-v26',ignore_errors=True)
for f in ('drawable/ic_launcher_background.xml','drawable-v24/ic_launcher_foreground.xml'):
    if os.path.exists(f'{res}/{f}'): os.remove(f'{res}/{f}')
# ---- Manifest permissions (no INTERNET: app is fully offline) ----
m='android/app/src/main/AndroidManifest.xml'
s=open(m).read()
s=re.sub(r'\s*<uses-permission android:name="android.permission.INTERNET"\s*/>','',s)
names=['CAMERA','RECORD_AUDIO','ACCESS_FINE_LOCATION','ACCESS_COARSE_LOCATION','POST_NOTIFICATIONS','READ_MEDIA_IMAGES','READ_MEDIA_VIDEO','READ_MEDIA_AUDIO']
perms=''.join('    <uses-permission android:name="android.permission.%s" />\n'%p for p in names)
perms+='    <uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" android:maxSdkVersion="32" />\n'
s=s.replace('</manifest>',perms+'</manifest>')
open(m,'w').write(s)
# ---- Version ----
g='android/app/build.gradle'
t=open(g).read()
t=re.sub(r'versionCode \d+','versionCode 388',t)
t=re.sub(r'versionName "[^"]*"','versionName "38.8"',t)
open(g,'w').write(t)
PY

cp MainActivity.java android/app/src/main/java/com/leafdustbin/app/MainActivity.java

cd android
chmod +x gradlew
./gradlew assembleDebug
