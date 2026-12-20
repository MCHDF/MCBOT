package me.mchdf.mcbot.xp.card;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** 테마와 값을 받아 XP 카드 이미지를 만듭니다. */
public final class XPCardRenderer {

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

    public static byte[] png(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
