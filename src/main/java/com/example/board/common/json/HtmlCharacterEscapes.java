package com.example.board.common.json;

import com.fasterxml.jackson.core.SerializableString;
import com.fasterxml.jackson.core.io.CharacterEscapes;

/**
 * JSON 문자열의 &lt; &gt; &amp; ' 를 \u003c 형태로 쓴다. 값은 그대로다 (JSON.parse 결과 동일).
 * JSON 응답이 실수로 HTML 로 해석되거나 &lt;script&gt; 안에 끼워 넣어져도 태그가 되지 않게 하는 방어.
 */
public class HtmlCharacterEscapes extends CharacterEscapes {

    private final int[] escapes;

    public HtmlCharacterEscapes() {
        escapes = CharacterEscapes.standardAsciiEscapesForJSON();
        escapes['<'] = CharacterEscapes.ESCAPE_STANDARD;
        escapes['>'] = CharacterEscapes.ESCAPE_STANDARD;
        escapes['&'] = CharacterEscapes.ESCAPE_STANDARD;
        escapes['\''] = CharacterEscapes.ESCAPE_STANDARD;
    }

    @Override
    public int[] getEscapeCodesForAscii() {
        return escapes;
    }

    @Override
    public SerializableString getEscapeSequence(int ch) {
        return null;
    }
}
