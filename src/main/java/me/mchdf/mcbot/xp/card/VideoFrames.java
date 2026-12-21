package me.mchdf.mcbot.xp.card;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 투명 배경이 있는 동영상(webm · VP9)을 장면별 그림으로 풉니다. Discord의 움직이는 이름표가 이 형식입니다.
 * <p>
 * Java에는 이 동영상을 푸는 기능이 없어서 서버에 설치된 {@code ffmpeg}를 실행합니다.
 * ffmpeg가 없으면 {@link IOException}이 나고, 부르는 쪽은 정지 그림으로 대신합니다.
 */
public final class VideoFrames {

    /** 초당 장면 수. Discord 이름표 원본(약 12fps)과 같고, 아바타 장식(83ms)과도 맞습니다. */
    private static final int FPS = 12;
    private static final int MAX_FRAMES = 120;
    private static final int TIMEOUT_SECONDS = 10;

    private VideoFrames() {
    }

    /**
     * @param width  풀어낸 장면의 너비 (동영상 크기가 달라도 이 크기로 맞춥니다)
     * @param height 풀어낸 장면의 높이
     * @return 장면들 (최대 {@value #MAX_FRAMES}개). 장면마다 {@code 1000 / FPS}ms
     * @throws IOException ffmpeg를 실행할 수 없거나, 동영상을 풀지 못했거나, 시간이 너무 오래 걸린 경우
     */
    public static ProfileDecor.Animation decode(byte[] video, int width, int height) throws IOException, InterruptedException {
        if (width <= 0 || height <= 0 || width > 2048 || height > 2048) {
            throw new IOException("장면 크기가 범위를 벗어남: " + width + "x" + height);
        }
        // 입력을 파이프로 주면 ffmpeg가 읽는 것과 내보내는 것이 서로 막힐 수 있어 임시 파일로 건넨다.
        Path input = Files.createTempFile("mcbot-nameplate-", ".webm");
        Process process = null;
        try {
            Files.write(input, video);
            process = new ProcessBuilder("ffmpeg", "-nostdin", "-v", "error",
                    // 기본 VP9 디코더는 투명도를 버리므로 libvpx를 지정한다.
                    "-c:v", "libvpx-vp9", "-i", input.toString(),
                    "-frames:v", String.valueOf(MAX_FRAMES),
                    "-vf", "fps=" + FPS + ",scale=" + width + ":" + height,
                    "-f", "rawvideo", "-pix_fmt", "rgba", "pipe:1")
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            process.getOutputStream().close();
            // 출력이 멈춘 채 끝나지 않으면 읽기도 끝나지 않으므로, 제한 시간이 지나면 ffmpeg를 끝낸다.
            Process running = process;
            AtomicBoolean killed = new AtomicBoolean();
            Thread watchdog = Thread.ofVirtual().start(() -> {
                try {
                    if (!running.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                        killed.set(true);
                        running.destroyForcibly();
                    }
                } catch (InterruptedException ignored) {
                    // 읽기가 끝나 더 지켜볼 필요가 없다.
                }
            });

            int frameBytes = width * height * 4;
            List<BufferedImage> frames = new ArrayList<>();
            try (InputStream out = process.getInputStream()) {
                byte[] raw = new byte[frameBytes];
                while (frames.size() < MAX_FRAMES && out.readNBytes(raw, 0, frameBytes) == frameBytes) {
                    frames.add(image(raw, width, height));
                }
            } finally {
                watchdog.interrupt();
            }
            // 중간에 끊긴 동영상은 장면이 몇 개 나왔더라도 쓰지 않는다 (잘린 채로 기억되지 않도록).
            if (killed.get() || !process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new IOException("ffmpeg가 제한 시간 안에 끝나지 않음");
            }
            if (frames.size() < 2) {
                throw new IOException("동영상에서 장면을 얻지 못함 (ffmpeg 종료 코드 " + process.exitValue() + ")");
            }
            int[] delays = new int[frames.size()];
            java.util.Arrays.fill(delays, Math.round(1000f / FPS));
            return new ProfileDecor.Animation(frames, delays);
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
            Files.deleteIfExists(input);
        }
    }

    /** RGBA 바이트(알파를 곱하지 않은 값)를 그림으로 옮깁니다. */
    private static BufferedImage image(byte[] rgba, int width, int height) {
        int[] pixels = new int[width * height];
        for (int i = 0, p = 0; i < pixels.length; i++, p += 4) {
            pixels[i] = (rgba[p + 3] & 0xFF) << 24 | (rgba[p] & 0xFF) << 16 | (rgba[p + 1] & 0xFF) << 8 | (rgba[p + 2] & 0xFF);
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        return image;
    }
}
