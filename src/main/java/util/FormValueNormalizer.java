package util;

/**
 * form入力値の共通正規化クラス。
 *
 * JavaScriptを通らない送信でも同じ登録ルールを適用するため、
 * Servlet側でDB登録前・検索前に必ず呼び出す。
 */
public final class FormValueNormalizer {

	private FormValueNormalizer() {
	}

	// ------------------------------------------------------------
	// 処理概要：DB登録・更新・検索条件に使うform入力値を正規化する
	// 目的　　：表記ゆれ、登録エラー、検索不一致、画面表示不具合を防止する
	// 注意点　：画面側JavaScriptだけに依存せず、Servlet側でも必ずこの処理を通す
	// ------------------------------------------------------------

	/**
	 * 入力値をDB登録・検索前に正規化する。
	 *
	 * @param value JSPのformから送信された値
	 * @return nullを空文字にし、全角英数字・全角スペースを半角化して前後スペースを除去した値
	 */
	public static String normalize(String value) {
		if (value == null) {
			return "";
		}

		// ------------------------------------------------------------
		// 処理概要：form入力値をDB登録前に正規化する
		// 目的　　：表記ゆれ、登録エラー、画面表示不具合を防止する
		// 処理内容：前後スペース除去、半角変換、不正文字チェックを行う
		// ------------------------------------------------------------
		String normalized = toHalfWidth(value)
				.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "")
				.replaceAll("[<>\"'`\\\\;&|]", "")
				.trim()
				.replaceAll("[ \\t\\r\\n]+", " ");

		return normalized;
	}

	/**
	 * 画面表示用に文字列を正規化する。
	 *
	 * @param value JSPで表示するDB値または画面表示値
	 * @return nullを空文字にし、全角英数字・全角スペース・連続空白を整理した表示用文字列
	 */
	public static String normalizeForDisplay(String value) {
		if (value == null) {
			return "";
		}

		// ------------------------------------------------------------
		// 処理概要：一覧表示前に表示用文字列を正規化する
		// 目的　　：全角スペースや連続空白による表示崩れ、検索条件との表記ゆれを防止する
		// 注意点　：HTML特殊文字のエスケープはJSP側のh()で行うため、ここでは削除しない
		// ------------------------------------------------------------
		return toHalfWidth(value)
				.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "")
				.trim()
				.replaceAll("[ \\t\\r\\n]+", " ");
	}

	/**
	 * 名前・会社名など、日本語表記を保持する項目を正規化する。
	 *
	 * @param value JSPのformから送信された日本語を含む値
	 * @return 全角英数字・全角記号・全角スペースだけを半角化し、カタカナは維持した値
	 */
	public static String normalizeJapaneseText(String value) {
		if (value == null) {
			return "";
		}

		// 名前のカタカナ表記はDBの実値を維持し、文字間の空白だけを半角スペース1つへ統一する。
		return toHalfWidthAsciiAndSpace(value)
				.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "")
				.replaceAll("[<>\"'`\\\\;&|]", "")
				.trim()
				.replaceAll("[ \\t\\r\\n]+", " ");
	}

	/**
	 * 表示用に全角カタカナを半角カタカナへ変換する。
	 *
	 * @param value 変換前文字列
	 * @return カタカナを半角化した文字列
	 */
	public static String toHalfWidthKatakana(String value) {
		if (value == null) {
			return "";
		}

		StringBuilder builder = new StringBuilder();

		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);

			switch (c) {
			case '。': builder.append('｡'); break;
			case '「': builder.append('｢'); break;
			case '」': builder.append('｣'); break;
			case '、': builder.append('､'); break;
			case '・': builder.append('･'); break;
			case 'ヲ': builder.append('ｦ'); break;
			case 'ァ': builder.append('ｧ'); break;
			case 'ィ': builder.append('ｨ'); break;
			case 'ゥ': builder.append('ｩ'); break;
			case 'ェ': builder.append('ｪ'); break;
			case 'ォ': builder.append('ｫ'); break;
			case 'ャ': builder.append('ｬ'); break;
			case 'ュ': builder.append('ｭ'); break;
			case 'ョ': builder.append('ｮ'); break;
			case 'ッ': builder.append('ｯ'); break;
			case 'ー': builder.append('ｰ'); break;
			case 'ア': builder.append('ｱ'); break;
			case 'イ': builder.append('ｲ'); break;
			case 'ウ': builder.append('ｳ'); break;
			case 'エ': builder.append('ｴ'); break;
			case 'オ': builder.append('ｵ'); break;
			case 'カ': builder.append('ｶ'); break;
			case 'キ': builder.append('ｷ'); break;
			case 'ク': builder.append('ｸ'); break;
			case 'ケ': builder.append('ｹ'); break;
			case 'コ': builder.append('ｺ'); break;
			case 'サ': builder.append('ｻ'); break;
			case 'シ': builder.append('ｼ'); break;
			case 'ス': builder.append('ｽ'); break;
			case 'セ': builder.append('ｾ'); break;
			case 'ソ': builder.append('ｿ'); break;
			case 'タ': builder.append('ﾀ'); break;
			case 'チ': builder.append('ﾁ'); break;
			case 'ツ': builder.append('ﾂ'); break;
			case 'テ': builder.append('ﾃ'); break;
			case 'ト': builder.append('ﾄ'); break;
			case 'ナ': builder.append('ﾅ'); break;
			case 'ニ': builder.append('ﾆ'); break;
			case 'ヌ': builder.append('ﾇ'); break;
			case 'ネ': builder.append('ﾈ'); break;
			case 'ノ': builder.append('ﾉ'); break;
			case 'ハ': builder.append('ﾊ'); break;
			case 'ヒ': builder.append('ﾋ'); break;
			case 'フ': builder.append('ﾌ'); break;
			case 'ヘ': builder.append('ﾍ'); break;
			case 'ホ': builder.append('ﾎ'); break;
			case 'マ': builder.append('ﾏ'); break;
			case 'ミ': builder.append('ﾐ'); break;
			case 'ム': builder.append('ﾑ'); break;
			case 'メ': builder.append('ﾒ'); break;
			case 'モ': builder.append('ﾓ'); break;
			case 'ヤ': builder.append('ﾔ'); break;
			case 'ユ': builder.append('ﾕ'); break;
			case 'ヨ': builder.append('ﾖ'); break;
			case 'ラ': builder.append('ﾗ'); break;
			case 'リ': builder.append('ﾘ'); break;
			case 'ル': builder.append('ﾙ'); break;
			case 'レ': builder.append('ﾚ'); break;
			case 'ロ': builder.append('ﾛ'); break;
			case 'ワ': builder.append('ﾜ'); break;
			case 'ン': builder.append('ﾝ'); break;
			case 'ガ': builder.append("ｶﾞ"); break;
			case 'ギ': builder.append("ｷﾞ"); break;
			case 'グ': builder.append("ｸﾞ"); break;
			case 'ゲ': builder.append("ｹﾞ"); break;
			case 'ゴ': builder.append("ｺﾞ"); break;
			case 'ザ': builder.append("ｻﾞ"); break;
			case 'ジ': builder.append("ｼﾞ"); break;
			case 'ズ': builder.append("ｽﾞ"); break;
			case 'ゼ': builder.append("ｾﾞ"); break;
			case 'ゾ': builder.append("ｿﾞ"); break;
			case 'ダ': builder.append("ﾀﾞ"); break;
			case 'ヂ': builder.append("ﾁﾞ"); break;
			case 'ヅ': builder.append("ﾂﾞ"); break;
			case 'デ': builder.append("ﾃﾞ"); break;
			case 'ド': builder.append("ﾄﾞ"); break;
			case 'バ': builder.append("ﾊﾞ"); break;
			case 'ビ': builder.append("ﾋﾞ"); break;
			case 'ブ': builder.append("ﾌﾞ"); break;
			case 'ベ': builder.append("ﾍﾞ"); break;
			case 'ボ': builder.append("ﾎﾞ"); break;
			case 'パ': builder.append("ﾊﾟ"); break;
			case 'ピ': builder.append("ﾋﾟ"); break;
			case 'プ': builder.append("ﾌﾟ"); break;
			case 'ペ': builder.append("ﾍﾟ"); break;
			case 'ポ': builder.append("ﾎﾟ"); break;
			case 'ヴ': builder.append("ｳﾞ"); break;
			default: builder.append(c); break;
			}
		}

		return builder.toString();
	}

	/**
	 * 全角英数字・全角記号・全角スペースを半角へ変換する。
	 *
	 * @param value 変換前文字列
	 * @return 半角化した文字列
	 */
	private static String toHalfWidth(String value) {
		return toHalfWidthKatakana(toHalfWidthAsciiAndSpace(value));
	}

	/**
	 * 全角英数字・全角記号・全角スペースだけを半角へ変換する。
	 * 名前項目など、カタカナ表記を変更してはいけない項目からも使用する。
	 */
	private static String toHalfWidthAsciiAndSpace(String value) {
		StringBuilder builder = new StringBuilder();

		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);

			// 名前や備考などの空白は全角ではなく半角スペースとして保存する。
			if (c == '\u3000') {
				builder.append(' ');
			} else if (c >= '\uFF01' && c <= '\uFF5E') {
				// 全角英数字・全角記号はUnicodeの差分を利用して半角へ変換する。
				builder.append((char) (c - 0xFEE0));
			} else {
				builder.append(c);
			}
		}

		return builder.toString();
	}
}
