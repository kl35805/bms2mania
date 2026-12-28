package io.github.kl35805.bms2mania.osu;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * osu!의 기본 타격음을 끄는 무음 샘플.
 * <p>
 * 키음은 모두 음원에 합쳐 넣으므로, 키를 누를 때 나는 타격음은 없어야 한다.
 * 맵 폴더에 같은 이름의 샘플이 있으면 osu!는 스킨 대신 그 샘플을 쓰므로, 길이 0인 WAV를 넣는다.
 * 타이밍 포인트가 Normal 세트의 커스텀 1번을 쓰므로 번호 없는 이름이다.
 * <p>
 * osu! 설정의 "Ignore beatmap hitsounds"를 켜면 스킨 소리가 난다.
 */
public final class Hitsounds {

    /** 무음으로 바꾸는 샘플 이름. 타격음과 추가음(휘슬, 피니시, 클랩)이다. */
    public static final List<String> NAMES = List.of(
            "normal-hitnormal.wav", "normal-hitwhistle.wav", "normal-hitfinish.wav", "normal-hitclap.wav");

    private Hitsounds() {
    }

    /** {@code .osz}에 넣을 무음 샘플들. */
    public static List<OszWriter.Entry> silent() {
        byte[] wav = silentWav();
        return NAMES.stream().map(name -> new OszWriter.Entry(name, wav)).toList();
    }

    /** 소리가 없는 44.1kHz 16비트 스테레오 WAV (헤더 44바이트뿐). */
    static byte[] silentWav() {
        ByteBuffer wav = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        wav.put(ascii("RIFF")).putInt(36).put(ascii("WAVE"));
        wav.put(ascii("fmt ")).putInt(16).putShort((short) 1).putShort((short) 2)
                .putInt(44_100).putInt(44_100 * 4).putShort((short) 4).putShort((short) 16);
        wav.put(ascii("data")).putInt(0);
        return wav.array();
    }

    private static byte[] ascii(String id) {
        return id.getBytes(StandardCharsets.US_ASCII);
    }
}
