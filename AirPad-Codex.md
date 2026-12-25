# AirPad｜Codex 実装指示書

Android スマホを Bluetooth Classic HID のマウス・キーボード・メディアリモコンとして動作させる。基本機能はオフラインで完結し、PC 側の専用アプリは不要。実機確認は `AirPad-Human.md` の A01〜A08 と照合する。

## 確定仕様

- **Material 3 Expressive** と [Google Fonts の Material Symbols](https://fonts.google.com/icons) を使用。アイコンは Rounded で統一し、必要なベクターを同梱する。
- **専用マウスボタンを置かない。** 左・中・右クリック用の固定領域、配置設定、空白も作らない。クリック機能はジェスチャーで提供する。
- 縦横とも **上または下に移せるツールバー＋残りの操作面**。操作面をスワイプして別画面へ移動しない。
- キーボード、メディア、プレゼン、テンキー、カスタムマクロを実装する。どのパネルでもトラックパッドを独立して ON/OFF できる。
- 常時表示はアイコン中心。日本語は「接続」「追加」「上下」「感度」「割当」など短い語にする。権限・エラー・解除手順は次の操作が分かる長さを確保する。

## Git運用

Gitを使用して変更履歴を管理する。

作業開始時に以下を実施する。

- git status
- git branch --show-current
- git log -5 --oneline

機能開発はfeatureブランチで行う。
不具合修正はfixブランチで行う。

機能単位でビルドとテストを行う。
正常な変更は自動的にコミットする。

コミット前に差分を確認する。
自分が変更した対象ファイルのみステージする。

コミットメッセージは以下に従う。

- feat: 新機能
- fix: 不具合修正
- refactor: リファクタリング
- docs: ドキュメント
- test: テスト
- chore: 開発環境・設定

## 画面と操作

### A02・A03　配置と表示状態

初期値は上バー、パッド ON、パネルなし。端末の向き・バー位置・選択パネル・パッド有効状態を独立して保持する。縦横切替は専用ボタン。向き固定が効かない大画面では領域の上下分割と左右分割を切り替える。

| パッド | パネル | ツールバー以外の領域 |
|---|---|---|
| ON | なし | 全面パッド |
| ON | あり | 縦は上にパッド、横は左にパッド。境界の専用ハンドルで比率変更 |
| OFF | あり | 全面パネル。パッドの描画・タッチ受信・余白をなくす |
| OFF | なし | 直前のパネルを復元。履歴なしならテンキーを開く |

- [ ] バーの上下移動はメニューの「上へ／下へ」で行う。編集時のみハンドルのドラッグでも移動できる。位置と並び順を保存する。
- [ ] 接続状態、パッド切替、その他メニューを常に到達可能にする。設定・回転・上下移動・編集はメニューからも開ける。ロック中のみ解除用の鍵を残せる。
- [ ] バー編集でパネル起動ボタンの追加・削除・並べ替え・初期化を提供。再生や次のスライドなど単独の操作もピン留め可能にする。狭い幅では低優先項目をメニューに移し、すべてのモードへ到達できるようにする。
- [ ] ON で選択中のモードを再タップすると全面パッド。OFF ではパネルを維持する。パッドを再度 ON にすると直前の分割比を復元する。
- [ ] パッド OFF 時はマクロや追加キーの表示行数を増やす。標準テンキーは配列を維持してキーを拡大する。ボタンが収まらない場合は明示的なページボタンを使う。
- [ ] 接続先一覧とクイック設定はボタンで開く Bottom Sheet、感度は小型 Popup、詳細設定と初回案内は専用画面。モーダル表示中は背面入力を止める。

### A08　アイコンと文字

| 用途 | Material Symbols 候補 | 補助ラベル |
|---|---|---|
| 接続先 | bluetooth / bluetooth_connected | 接続 |
| パッド切替 | touchpad_mouse / touchpad_mouse_off | パッド |
| 文字入力 | keyboard | キー |
| メディア | play_circle | メディア |
| プレゼン | slideshow | 発表 |
| テンキー | dialpad | テンキー |
| マクロ | grid_view | マクロ |
| 回転・上下移動 | screen_rotation / swap_vert | 回転・上下 |
| 設定・編集 | settings / edit | 設定・編集 |

- [ ] 採用アイコンの存在とライセンスを確認。通常操作ボタンには長押しツールチップ、読み上げ名、状態説明、原則48dp以上のタッチ領域を付ける。長押しに操作を割り当てたキーには別のヘルプを用意する。
- [ ] 選択中は背景形状・塗り・色を併用する。接続先名は短縮表示し、接続シートでは全文を読めるようにする。省略した状態でも送信先を確認できるようにする。
- [ ] 日本語・英語をリソース化。小画面、横画面、文字倍率200%、TalkBack、明暗テーマで重なりと操作不能を確認する。

## 実装順序と完了条件

### 1　A01 接続を先に検証

- [ ] 既存コードと開発環境を確認。新規なら Kotlin、minSdk 28、Compose、Material 3 Expressive、Navigation Compose、Hilt、Coroutines、StateFlow、DataStore を採用。互換性のある安定版を優先し、実験的 UI は共通部品内に隔離する。
- [ ] HID Device 対応、Bluetooth 有効状態、権限を確認する。Android 12 以降は CONNECT、検出可能化に ADVERTISE、端末側で探索する機能を使う場合のみ SCAN。旧 OS 用権限も分岐する。
- [ ] HID Device のプロファイルを取得し、Mouse 01、Keyboard 02、Consumer Control 03 の複合 Descriptor を登録。ID、長さ、符号、ビット配置をテストする。
- [ ] 登録結果は onAppStatusChanged、接続結果は onConnectionStateChanged で判定。非対応、権限待ち、無効、登録中、待機、ペアリング、接続中、接続済み、再接続、失敗を区別する。
- [ ] PC から検出・ペアリングし、選択した1台だけに送信する。前回の相手へ再接続し、失敗時は回数制限付きで再試行。手動切断後は自動再接続を止める。
- [ ] まず移動、タップ、英字入力が試せるデバッグ APK と導入方法を渡す。実機結果を待つ間も疑似接続で UI・自動テストを進める。

### 2　A04・A07 入力処理と復帰

- [ ] 1本指で相対移動、タップで左、ダブルタップでダブルクリック、2回目を保持して移動でドラッグ。長押しまたは2本指タップで右、3本指タップで中クリック。
- [ ] 2本指で縦横スクロール、ピンチで接続先別の拡大縮小、3本指移動で任意のショートカット。指の増減時は基準点を更新し、スクロール後の誤クリックを防ぐ。
- [ ] ポインター移動は小数の残差を保持して集約し、送信範囲を超えた差分は分割する。押下・解放の順序を守る。高頻度入力で画面全体を再描画しない。
- [ ] パッド OFF、回転、モーダル、パネル変更、タッチ取消、切断前にキー・マウス・メディアを解放。通信断ではローカル状態と送信待ちを破棄し、再接続時は中立レポートから開始する。
- [ ] 前面利用を基本にする。Activity 再生成で二重登録しない。OS が HID 登録を解除したら前面復帰時に登録と接続を再確認する。
- [ ] 没入表示、WindowInsets、対応 OS での左右ジェスチャー除外、端の余白、BackHandler を組み合わせる。ホーム動作の完全禁止は保証しない。操作ロック中はパッドと選択済みパネルを使え、鍵の長押しで解除できる。

### 3　A05・A06 入力パネル

| パネル | 実装内容 | 合格条件 |
|---|---|---|
| キーボード | 独自 Compose キー、JIS/US、矢印、編集、F1〜F12、IME 切替、変換、無変換、修飾キー、ショートカット | PC の IME で nihon → 日本を1回確定。記号・修飾キーも検証 |
| メディア | 再生／一時停止、次、前、音量±、消音 | Consumer Control の押下と解放が対になる |
| プレゼン | 前後、開始、終了、暗転、端末内タイマー | 対象アプリ別の割当を変更でき、タイマーは送信しない |
| テンキー | 0〜9、小数点、四則、Enter、削除、Num Lock | Num Lock の影響を説明し、数字列キーへの切替を用意 |
| マクロ | 名前、アイコン、キーの組合せ、順序、待ち時間、並べ替え、編集、停止 | 明示タップで1回実行。切断・接続先変更で中止し再開しない |

- [ ] 操作用キーボードでは Android IME を起動しない。物理キー相当の HID Usage を送り、変換は接続先だけで行う。設定名の編集時は HID 送信を止めて通常の Android IME を使う。
- [ ] 修飾キーはタップで次の1回、長押しで固定。Windows・macOS・Linux で編集操作や日本語切替を変更できるようにする。接続先 IME の状態を推測して表示しない。
- [ ] マクロはキー操作を対象とし、入力履歴やパスワードを記録しない。取り込んだ設定やマクロは確認後に反映し、自動実行しない。

### 4　設定・拡張

- [ ] **パッド・指操作**　感度100%、加速、精密操作、慣性、スクロール反転、ドラッグ固定、誤タップ対策、判定時間、指ごとの割当、練習画面。
- [ ] **Bluetooth**　お気に入り、別名、再接続、端末別の OS・配列・感度・方向・パネル設定。診断や初期化から復旧できるようにする。
- [ ] **キー**　高さ、間隔、リピート、振動、修飾キー、特殊キー、ショートカット編集。
- [ ] **表示・外観**　自動回転、前回の向き、左利き、バー自動非表示と復帰ボタン、全画面、暗色初期値、明色、システム連動、Dynamic Color、OLED 黒、背景、接触表示、動きの軽減。
- [ ] **電力・便利機能**　接続中の消灯防止、無操作で減光・送信休止・任意切断、アプリ内輝度、振動強度、省電力／標準／低遅延、起動用クイック設定タイルとショートカット。実測前に遅延値を保証しない。
- [ ] **その他**　設定の入出力・初期化、登録状態、送信件数、エラー種別、バージョン、OSS 表示、プライバシー説明。ログに入力内容や端末アドレスを残さない。
- [ ] **後続拡張**　スマホ IME の確定文字を送る Text Mode は専用 PC 受信アプリと別の通信経路で実装する。直接入力と排他にし、未確定文字を送らない。基本版から独立させる。

## 保守と検証

単一 app モジュールから始める。MVVM と単方向データフローを使い、Composable に Bluetooth 接続処理を置かない。

| 配置 | 主な責務・ファイル |
|---|---|
| navigation / di | AppNavHost、ルート、依存関係 |
| core/bluetooth | BluetoothController、HidDeviceCallback、ReconnectManager |
| core/hid | HidDescriptor、各 Report、HidReportSender |
| core/input | GestureRecognizer、PointerProcessor、KeyboardMapper、InputDispatcher |
| core/designsystem / core/system | テーマ、アイコン、共通部品、没入表示、向き、振動 |
| data | SettingsRepository、DeviceRepository、DataStore、設定移行 |
| feature/remote | RemoteScreen、RemoteViewModel、RemoteUiState、操作イベント、縦横レイアウト、バー編集 |
| feature/trackpad / feature/keyboard | パッド面、キー、配列、ショートカット |
| feature/media / presentation / numpad / macro | 各パネルの表示・設定・操作 |
| feature/connection / settings / onboarding | 接続シート、詳細設定、初回案内 |
| test / androidTest / docs | 単体試験、Compose UI 試験、実機結果、HID 仕様と変更履歴 |

- [ ] 状態遷移、ジェスチャー競合、キー解放、再接続、マクロ中断、設定復元を単体試験する。
- [ ] 縦横 × バー上下 × パッド ON/OFF × 5パネルの40通りと全面パッドを UI 試験する。OFF 時の空白・誤送信、回転後の復元、狭幅時のメニューを重点確認する。
- [ ] Gradle Wrapper で `./gradlew testDebugUnitTest lintDebug assembleDebug` を実行。接続可能なテスト端末では `./gradlew connectedDebugAndroidTest` も実行する。
- [ ] APK、導入手順、変更点、テスト結果、未検証項目を渡す。A01〜A08 ごとに自動試験と本人の実機結果を分け、未確認を合格扱いにしない。署名鍵をコミットせず公開操作は本人に任せる。

## 公式資料

- [Material 3](https://m3.material.io/) ・ [Compose Material 3](https://developer.android.com/jetpack/androidx/releases/compose-material3) ・ [Material Symbols](https://fonts.google.com/icons)
- [BluetoothHidDevice](https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice) ・ [Bluetooth 権限](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions?hl=ja)
- [ジェスチャー制御](https://developer.android.com/develop/ui/views/touch-and-input/gestures/gesturenav?hl=ja) ・ [アプリ設計](https://developer.android.com/topic/architecture?hl=ja)
