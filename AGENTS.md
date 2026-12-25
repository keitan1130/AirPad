# AirPad 開発ガイド

作業前に [実装仕様](AirPad-Codex.md) と [実機確認票](AirPad-Human.md) の対象項目を読む。README は現在の APK の利用案内。予定機能を実装済みと書かない。

## 進め方

1. git status、git branch --show-current、git log -5 --oneline で作業状態を確認する。機能は feature/*、修正は fix/* で進める。
2. A01 の実機接続を優先する。実機待ちでも疑似送信先を使って A04/A07、A05/A06、A02/A03/A08 の独立した作業を進める。
3. 機能単位で Gradle Wrapper の testDebugUnitTest lintDebug assembleDebug を実行。端末があれば connectedDebugAndroidTest も行う。手順は README を参照。
4. 差分とステージ内容を確認し、自分の変更ファイルだけを明示して追加する。検証に成功した変更を自動コミットする。接頭辞は feat:、fix:、refactor:、docs:、test:、chore: を使う。
5. APK の場所、変更点、試験結果、未確認項目を報告する。A01〜A08 の自動試験と本人の実機結果を分ける。公開・署名鍵の管理は本人が行う。

## 実装の境界

- 単一 app、Kotlin、minSdk 28、Compose、MVVM。ViewModel から StateFlow で表示状態を渡し、UI イベントを戻す。Bluetooth API を Composable に置かない。
- core/bluetooth で登録・接続・復帰を管理し、コールバックで成功を判定。選択した1台に限定し、手動切断後の自動再接続を止める。探索しない限り SCAN は不要。
- core/hid は Mouse 01、Keyboard 02、Consumer 03。Descriptor とペイロードの長さ・符号・ビット・解放順を一緒にテストする。core/input に指操作と物理キー変換を集約する。
- 切替・回転・取消・モーダル・切断時に全入力を解放。通信断では保留操作を破棄し、復帰時は中立状態から始める。マクロは再開しない。
- feature 配下で画面を分ける。Material 3 Expressive、同梱の Material Symbols Rounded、日本語・英語リソース、読み上げ名、48dp を基本にする。固定マウスボタン・空き帯・操作面の画面遷移スワイプは禁止。
- パッド OFF では受信も余白もなくす。縦横 × バー上下 × ON/OFF × 5 パネルと全面パッドを検証する。操作キーは PC 側 IME だけを使う。
- 入力履歴・パスワードを保存しない。ログに入力内容や端末アドレスを出さない。鍵、ローカル設定、ビルド生成物をコミットしない。
