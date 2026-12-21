package me.mchdf.mcbot.xp.card;

import org.jetbrains.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;

/** 테마와 값을 받아 XP 카드 이미지를 만듭니다. */
public final class XPCardRenderer {

    /** 동시에 만드는 움직이는 카드 수. 기다리는 요청은 들어온 순서대로 자리를 받는다. */
    public static final int MAX_CONCURRENT_ANIMATIONS = 4;
    private static final Semaphore ANIMATION_SLOTS = new Semaphore(MAX_CONCURRENT_ANIMATIONS, true);

    private XPCardRenderer() {
    }

    /** 카드 한 장 ({@link CardDraw#WIDTH} × {@link CardDraw#HEIGHT}, 모서리 바깥은 투명) */
    public static BufferedImage card(CardTheme theme, CardData data) {
        return card(theme, data, 1.0);
    }

    /**
     * 카드를 {@code scale}배 크기로 그립니다. 그린 뒤에 줄이는 것이 아니라 처음부터 그 크기로 그리므로 글자가 흐려지지 않습니다.
     */
    public static BufferedImage card(CardTheme theme, CardData data, double scale) {
        int width = (int) Math.round(CardDraw.WIDTH * scale);
        int height = (int) Math.round(CardDraw.HEIGHT * scale);

        BufferedImage content = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = content.createGraphics();
        try {
            CardDraw.quality(g);
            g.scale(scale, scale);
            theme.painter.paint(g, data);
        } finally {
            g.dispose();
        }
        return roundCorners(content, theme.radius * scale);
    }

    /** 이미지의 네 모서리를 {@code radius}만큼 둥글게 잘라냅니다 (바깥은 투명). 0 이하면 그대로 돌려줍니다. */
    public static BufferedImage roundCorners(BufferedImage content, double radius) {
        if (radius <= 0) {
            return content;
        }
        int width = content.getWidth();
        int height = content.getHeight();

        // 클립으로 자르면 모서리가 계단처럼 보이므로, 매끄럽게 그린 둥근 사각형을 틀로 삼아 그 안에만 카드를 남긴다.
        BufferedImage rounded = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mask = rounded.createGraphics();
        try {
            CardDraw.quality(mask);
            mask.setColor(Color.WHITE);
            mask.fill(CardDraw.round(0, 0, width, height, radius));
            mask.setComposite(AlphaComposite.SrcIn);
            mask.drawImage(content, 0, 0, null);
        } finally {
            mask.dispose();
        }
        return rounded;
    }

    /**
     * 움직이는 카드(WebP). 아바타 장식이나 이름표가 움직이는 카드에서만 만들 수 있습니다.
     * 둘 다 움직이면 더 오래 도는 쪽의 장면 시간을 따르고, 다른 쪽은 그 시각에 맞는 장면을 고릅니다.
     *
     * @return 움직이는 것이 없거나 이 서버에서 WebP를 만들 수 없으면 null (그때는 {@link #png}를 씁니다)
     */
    public static @Nullable byte[] animatedWebp(CardTheme theme, CardData data) {
        ProfileDecor decor = data.decor();
        if (decor == null || !decor.isAnimated() || !theme.usesProfile) {
            return null;
        }
        ProfileDecor.Animation timeline = decor.decorationFrames();
        ProfileDecor.Animation other = decor.nameplateFrames();
        if (timeline == null || other != null && other.totalMs() > timeline.totalMs()) {
            timeline = other;
        }
        int[] delays = timeline.delaysMs();
        // 움직이는 카드 한 장은 장면 수십 개를 한꺼번에 들고 있어 130MB쯤 쓴다. 몰려도 메모리가 터지지 않게 동시에 만드는 수를 제한한다.
        try {
            ANIMATION_SLOTS.acquire();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
        try {
            List<BufferedImage> frames = new ArrayList<>();
            int time = 0;
            for (int delay : delays) {
                frames.add(card(theme, data.withDecor(decor.at(time))));
                time += Math.max(1, delay);
            }
            return AnimatedWebp.encode(frames, delays);
        } finally {
            ANIMATION_SLOTS.release();
        }
    }

    public static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
