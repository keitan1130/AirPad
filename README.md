# AirPad

Android スマホを Bluetooth Classic HID のトラックパッドとキーボードとして使うアプリです。PC 側の専用ソフトやインターネット接続は不要です。

## A01 接続検証版

Android 9 以上で HID Device に対応したスマホと、Bluetooth 対応の PC を用意します。OS のバージョンだけでは対応を判定できません。

1. Android Studio でこのフォルダを開き、SDK 37.1 と同梱 JDK を使って Gradle を同期します。Windows の PowerShell では次を実行します。

   ```powershell
   $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
   .\gradlew.bat testDebugUnitTest lintDebug assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

   adb は SDK の platform-tools にあります。USB デバッグを許可した実機を1台接続するか、Android Studio の Run で導入します。端末上の自動テストは .\gradlew.bat connectedDebugAndroidTest で実行できます。
2. Bluetooth を有効にし、AirPad を前面で開きます。接続シートで「許可」を押してから「追加」を選び、周辺機器の権限と一時的な検出を許可します。
3. PC の Bluetooth 設定からスマホを選び、確認内容が一致したら両方で承認します。接続シートで対象 PC を選び、接続済み表示と送信先を確認します。
4. PC で空のメモを開き、指を滑らせて移動、タップで左クリック、キーボードで英字を1回ずつ試します。再起動後の再接続も確認します。

接続できないときは、Bluetooth、アプリの「付近のデバイス」権限、前面表示、シートの状態を確認してください。最初からペアリングを削除する必要はありません。非対応や失敗時は [実機確認票](AirPad-Human.md) の形式で、端末名や個人情報を伏せて報告してください。

## 開発状況

初版の検証対象は A01 です。実機での互換性は未確認です。複数指操作、JIS/US の全キー、メディア、プレゼン、テンキー、マクロ、バー編集と設定は後続の開発対象です。

接続先の識別子を再接続用にアプリ内に保存します。「切断」で自動再接続を停止します。入力履歴は保存しません。バーの位置は画面回転時に維持しますが、再起動後の保存は未実装です。

アイコンは Google の [Material Symbols Rounded](https://developers.google.com/fonts/docs/material_symbols) を VectorDrawable に変換しています。[Apache License 2.0](app/src/main/assets/MaterialSymbols-LICENSE.txt) を APK に同梱しています。

[機能仕様と開発順序](AirPad-Codex.md) ・ [A01〜A08 の実機手順](AirPad-Human.md) ・ [開発ルール](AGENTS.md)
