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

実機ではまず A01 を確認してください。Bluetooth 接続と PC 側の挙動は未確認です。

バーのアイコンから各パネルを開きます。幅が狭いときは「⋮」から全パネルを選べます。アイコンの長押しで、端末の言語に応じて日本語または英語の説明が表示されます。パッド ON で同じパネルを選ぶと全面パッドに戻ります。パッド OFF では前回のパネル、履歴がなければテンキーが全面に表示されます。

パッドとパネルの境界にあるハンドルをドラッグして配分を変更できます。縦長・横長とパネルごとに調整を保持します。

- **キー**　英字、Space、Enter、Backspace、修飾キー（次の1回）。機能・編集キーのアイコンで矢印や変換・無変換に切り替えます。日本語変換は PC 側で有効にしてください。
- **メディア**　前後の曲、再生・一時停止、音量、消音。
- **発表**　Page Up / Down、F5、Esc、B。動作はプレゼンアプリに依存します。
- **テンキー**　数字が入力されないときは Num Lock を確認するか「数字列を使用」を選びます。
- **ショートカット**　全選択、コピー、貼り付け、元に戻す。macOS 用に Ctrl を Command に変更できます。

JIS/US の全キー、編集できるマクロ、バー編集、発表タイマーは今後の開発対象です。

## トラックパッドの使い方（A04・A07）

| 指操作 | PC への入力 |
|---|---|
| 1本指を滑らせる・タップ | 移動・左クリック |
| ダブルタップ・2回目を離さず移動 | ダブルクリック・ドラッグ |
| 長押しして離す・2本指タップ | 右クリック |
| 2本指を同じ方向へ動かす | 縦横スクロール |
| 3本指タップ | 中クリック |
| 3本指の左右移動 | 接続先別にオフ・履歴（Alt＋矢印）・タブ（Ctrl＋PgUp/PgDn）を切替 |
| ピンチ | 有効時のみ Ctrl＋ホイール。対応はPC側のアプリによります |

接続後に「メニュー」で感度（50〜300%）とピンチを接続先別に設定できます。初期値は100%とオフです。スクロール中に指を減らした場合はいったん全指を離します。複数指の操作感、回転中のドラッグ解除、接続先ごとの復元は実機未確認です。

設計時に [Open Bluetooth Keyboard and Mouse の TouchpadView](https://github.com/0xrushi/Open-Bluetooth-Keyboard-And-Mouse/blob/master/app/src/main/java/io/github/rushic24/btremote/ui/TouchpadView.kt) の移動量の蓄積と縦横ホイール処理を参照しました。

接続先の識別子を再接続用にアプリ内に保存します。「切断」で自動再接続を停止します。入力履歴は保存しません。メニューの二重矢印で変更したバー位置は再起動後も保持します。接続後にメニューで鍵のアイコンを押すと、パッドと表示中のパネルだけを使えます。鍵を長押しすると解除します。Android のホーム操作は制限しません。

アイコンは Google の [Material Symbols Rounded](https://developers.google.com/fonts/docs/material_symbols) を VectorDrawable に変換しています。[Apache License 2.0](app/src/main/assets/MaterialSymbols-LICENSE.txt) を APK に同梱しています。

[機能仕様と開発順序](AirPad-Codex.md) ・ [A01〜A08 の実機手順](AirPad-Human.md) ・ [開発ルール](AGENTS.md)
