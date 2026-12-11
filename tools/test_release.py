"""Fixtures indipendenti dall'SDK per i gate di release."""
import unittest
from check_release import check_manifest, check_dependencies

MANIFEST = '''<manifest xmlns:android="http://schemas.android.com/apk/res/android"
 package="io.github.fparri.nojacalc" android:versionName="1.4.27" android:versionCode="27">
 <uses-sdk android:minSdkVersion="26" android:targetSdkVersion="37"/>
 <application android:allowBackup="false" android:enableOnBackInvokedCallback="true">
 <activity android:name=".MainActivity" android:exported="true"/>
 <activity-alias android:name=".IconCoral" android:exported="true"/>
 <activity-alias android:name=".IconBlue" android:exported="true"/>
 <activity-alias android:name=".IconGraphite" android:exported="true"/>
 <activity android:name=".StatisticsActivity" android:exported="false"/>
 </application></manifest>'''
DEPS = '''releaseRuntimeClasspath - Runtime classpath
\\--- org.jetbrains.kotlin:kotlin-stdlib:2.2.10
     \\--- org.jetbrains:annotations:13.0
'''

class ReleaseTest(unittest.TestCase):
    def test_manifest(self):
        check_manifest(MANIFEST, '1.4.27', 27)
    def test_manifest_reject(self):
        for xml in (MANIFEST.replace('27"','28"'), MANIFEST.replace('<uses-sdk','<uses-permission android:name="android.permission.INTERNET"/><uses-sdk'), MANIFEST.replace('allowBackup="false"','allowBackup="true"'), MANIFEST.replace('exported="false"','exported="true"'), MANIFEST.replace('minSdkVersion="26"','minSdkVersion="28"')):
            with self.subTest(xml=xml), self.assertRaises(ValueError):
                check_manifest(xml,'1.4.27',27)
    def test_dependencies(self):
        check_dependencies(DEPS)
    def test_dependencies_reject(self):
        for report in (DEPS+'+--- androidx.core:core:1.0\n', DEPS+'+--- project :extra\n', DEPS+'FAILED', 'releaseRuntimeClasspath\nNo dependencies'):
            with self.subTest(report=report), self.assertRaises(ValueError):
                check_dependencies(report)

if __name__ == '__main__': unittest.main()
