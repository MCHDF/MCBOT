package me.mchdf.mcbot.xp.card.theme;

import me.mchdf.mcbot.xp.card.CardData;
import me.mchdf.mcbot.xp.card.CardDraw;
import me.mchdf.mcbot.xp.card.CardFonts.Family;
import me.mchdf.mcbot.xp.card.CardPainter;
import me.mchdf.mcbot.xp.card.CardText;
import me.mchdf.mcbot.xp.card.CardText.Style;
import me.mchdf.mcbot.xp.card.NameEffect;
import me.mchdf.mcbot.xp.card.ProfileDecor;
import me.mchdf.mcbot.xp.card.ProfileDecor.NameStyle;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * 11 · 프로필 꾸미기. 유저가 Discord 프로필에 건 꾸미기를 그대로 보여 줍니다.
 * <ul>
 *   <li>배경: 프로필 배너가 있으면 흐리고 어둡게 만든 배너, 없으면 단색</li>
 *   <li>아바타 장식: 아바타의 1.2배 크기로 겹침 (Discord와 같음)</li>
 *   <li>이름표: 이름 · 사용자명 줄 뒤에만 깔고, 그림은 오른쪽 끝에 붙임 (Discord 멤버 목록과 같음)</li>
 *   <li>이름 스타일: 글꼴 · 색 · 효과({@link NameEffect}). 진행 막대도 같은 색으로 채움. 스타일이 없으면 흰 이름에 강조 색 막대</li>
 * </ul>
 * 꾸미기가 하나도 없으면 단색 바탕에 아바타 · 이름 · 막대만 남습니다.
 */
public final class ProfileCard implements CardPainter {

    private static final int W = CardDraw.WIDTH;
    private static final int H = CardDraw.HEIGHT;

    private static final Color BASE = CardDraw.hex("#101114");
    private static final Color TEXT = CardDraw.hex("#F2F3F5");
    private static final Color MUTED = CardDraw.hex("#B9BCC4");
    private static final Color TRACK = new Color(255, 255, 255, 46);

    private static final Style NAME = new Style(Family.INTER, 700, 40);
    /** 이름 스타일의 글꼴로 쓸 때의 크기. 장식 글꼴은 같은 크기에서 Inter보다 작아 보여 조금 키운다. */
    private static final float STYLED_NAME_SIZE = 46;
    private static final Style HANDLE = new Style(Family.INTER, 500, 18);
    private static final Style LABEL = new Style(Family.INTER, 600, 14, 0.1f);
    private static final Style VALUE = new Style(Family.INTER, 800, 40);
    private static final Style CAPTION = new Style(Family.INTER, 600, 16);
    private static final Style INITIAL = new Style(Family.INTER, 700, 56);

    private static final float PAD = 40;
    private static final float AVATAR = 116;
    private static final float AVATAR_Y = 34;
    /** Discord는 장식을 아바타의 1.2배로 겹친다. */
    private static final float DECORATION_SCALE = 1.2f;

    private static final float PLATE_X = PAD + AVATAR + 12;
    private static final float PLATE_H = 96;
    private static final float PLATE_Y = AVATAR_Y + (AVATAR - PLATE_H) / 2f;
    private static final float PLATE_W = W - PAD - PLATE_X;
    private static final float PLATE_RADIUS = 18;

    // 배너 처리 값은 볼드 블록 · 서버 카드와 같다 (8px 흐림, 밝기 -60%). 채도는 그대로 둔다.
    private static final int BANNER_BLUR = 8;
    private static final double BANNER_BRIGHTNESS = 0.4;

    /**
     * 마지막으로 처리한 배너. 움직이는 카드는 같은 배너로 수십 장면을 그리므로 흐림을 한 번만 하려고 둔다.
     * 카드 한 장은 한 스레드가 처음부터 끝까지 그리므로 스레드마다 따로 기억한다 (여러 장을 동시에 그려도 서로 덮어쓰지 않도록).
     */
    private record Prepared(BufferedImage source, BufferedImage result) {
    }

    private final ThreadLocal<Prepared> prepared = new ThreadLocal<>();

    @Override
    public void paint(Graphics2D g, CardData data) {
        ProfileDecor decor = data.decor();
        BufferedImage nameplate = decor == null ? null : decor.nameplate();
        BufferedImage decoration = decor == null ? null : decor.avatarDecoration();
        NameStyle nameStyle = decor == null ? null : decor.nameStyle();

        // 배경
        CardDraw.fillRect(g, 0, 0, W, H, BASE);
        if (data.banner() != null) {
            g.drawImage(background(data.banner()), 0, 0, null);
        }

        if (nameplate != null) {
            nameplate(g, nameplate);
        }
        avatar(g, data, decoration);

        // 이름 · 사용자명. 이름표가 있으면 띠 안쪽 여백만큼 들여 쓴다.
        float textLeft = nameplate != null ? PLATE_X + 16 : PAD + AVATAR + 20;
        float textWidth = W - PAD - textLeft - (nameplate != null ? 16 : 0);
        float nameBaseline = PLATE_Y + 46;
        Style nameFont = nameFont(nameStyle);
        String name = CardText.ellipsize(g, data.displayName(), nameFont, textWidth);
        if (nameStyle == null || nameStyle.colors().isEmpty()) {
            CardText.drawBaseline(g, name, textLeft, nameBaseline, nameFont, TEXT);
        } else {
            NameEffect.draw(g, name, textLeft, nameBaseline, nameFont, nameStyle, decor.moment());
        }
        CardText.draw(g, CardText.ellipsize(g, data.handle(), HANDLE, textWidth), textLeft, nameBaseline + 10, CardText.NORMAL, HANDLE, MUTED);

        // 아래: LEVEL · RANK (왼쪽), XP (오른쪽), 막대
        float barTop = H - 32 - 14;
        float valueTop = barTop - 14 - 40;
        float baseline = CardText.baseline(g, VALUE, valueTop, 1f);
        float x = PAD;
        x += CardText.drawBaseline(g, "LEVEL", x, baseline, LABEL, MUTED) + 8;
        x += CardText.drawBaseline(g, String.valueOf(data.level()), x, baseline, VALUE, TEXT) + 28;
        x += CardText.drawBaseline(g, "RANK", x, baseline, LABEL, MUTED) + 8;
        CardText.drawBaseline(g, data.rankText(), x, baseline, VALUE, TEXT);

        float end = W - PAD;
        end -= drawRight(g, data.percentText(), end, baseline, TEXT) + 14;
        drawRight(g, CardData.number(data.xp()) + " / " + CardData.number(data.required()) + " XP", end, baseline, MUTED);

        // 진행 막대: 채움은 이름과 같은 색. 그라데이션은 막대 전체 길이에 걸치고, 채워진 만큼만 보인다.
        float barWidth = W - PAD * 2;
        CardDraw.fillRound(g, PAD, barTop, barWidth, 14, 7, TRACK);
        float filled = (float) (barWidth * data.progress());
        if (filled > 0) {
            BufferedImage bar = layer(g, barWidth, 14);
            Graphics2D b = graphics(g, bar);
            b.setColor(Color.WHITE);
            b.fill(CardDraw.round(0, 0, Math.max(filled, 14), 14, 7));
            b.setComposite(AlphaComposite.SrcIn);
            b.setPaint(paint(nameStyle, data.accent(), 0, barWidth));
            b.fillRect(0, 0, (int) Math.ceil(barWidth), 14);
            b.dispose();
            draw(g, bar, PAD, barTop);
        }
    }

    // ------------------------------------------------------------------ 조각

    private BufferedImage background(BufferedImage banner) {
        Prepared last = prepared.get();
        if (last != null && last.source() == banner) {
            return last.result();
        }
        BufferedImage blurred = CardDraw.blur(CardDraw.cover(banner, W, H), BANNER_BLUR);
        BufferedImage result = CardDraw.dim(blurred, BANNER_BRIGHTNESS, 1.0);
        prepared.set(new Prepared(banner, result));
        return result;
    }

    /** 이름 줄 뒤의 띠. 옅은 바탕 위에 이름표 그림을 높이에 맞춰 오른쪽 끝에 붙인다. */
    private static void nameplate(Graphics2D g, BufferedImage nameplate) {
        Shape shape = CardDraw.round(0, 0, PLATE_W, PLATE_H, PLATE_RADIUS);
        BufferedImage art = layer(g, PLATE_W, PLATE_H);
        Graphics2D p = graphics(g, art);
        double artWidth = PLATE_H * nameplate.getWidth() / (double) nameplate.getHeight();
        AffineTransform fit = AffineTransform.getTranslateInstance(PLATE_W - artWidth, 0);
        fit.scale(artWidth / nameplate.getWidth(), PLATE_H / nameplate.getHeight());
        p.drawImage(nameplate, fit, null);
        p.dispose();

        // 그림은 띠 모양 안에만 남긴다: 매끄럽게 그린 띠를 틀로 삼는다 (클립으로 자르면 둥근 모서리가 계단처럼 보인다).
        BufferedImage plate = layer(g, PLATE_W, PLATE_H);
        p = graphics(g, plate);
        p.setColor(Color.WHITE);
        p.fill(shape);
        p.setComposite(AlphaComposite.SrcIn);
        p.setTransform(new AffineTransform());
        p.drawImage(art, 0, 0, null);
        double scale = scale(g);
        p.scale(scale, scale);
        // 그림 뒤에 옅은 바탕을 깐다.
        p.setComposite(AlphaComposite.DstOver);
        p.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 16), PLATE_W, 0, new Color(255, 255, 255, 34)));
        p.fill(shape);
        p.dispose();
        draw(g, plate, PLATE_X, PLATE_Y);
    }

    /** 원형 아바타(없으면 머리글자)와 그 위의 장식 */
    private static void avatar(Graphics2D g, CardData data, BufferedImage decoration) {
        BufferedImage round = layer(g, AVATAR, AVATAR);
        Graphics2D a = graphics(g, round);
        // 투명한 아바타 뒤가 비지 않도록 바탕을 먼저 깔고, 매끄럽게 그린 원 안에만 사진을 남긴다.
        a.setColor(data.avatar() == null ? data.accent() : BASE);
        a.fill(CardDraw.round(0, 0, AVATAR, AVATAR, AVATAR / 2));
        if (data.avatar() == null) {
            CardText.drawCentered(a, data.initial(), 0, 0, AVATAR, AVATAR, INITIAL, BASE);
        } else {
            a.setComposite(AlphaComposite.SrcAtop);
            BufferedImage photo = CardDraw.cover(data.avatar(), round.getWidth(), round.getHeight());
            a.setTransform(new AffineTransform());
            a.drawImage(photo, 0, 0, null);
        }
        a.dispose();
        draw(g, round, PAD, AVATAR_Y);

        if (decoration != null) {
            float size = AVATAR * DECORATION_SCALE;
            float offset = (size - AVATAR) / 2f;
            BufferedImage scaled = layer(g, size, size);
            scaled = CardDraw.cover(decoration, scaled.getWidth(), scaled.getHeight());
            draw(g, scaled, PAD - offset, AVATAR_Y - offset);
        }
    }

    // ------------------------------------------------------------------ 이름 스타일

    private static Style nameFont(NameStyle style) {
        Family family = style == null ? null : style.family();
        return family == null ? NAME : new Style(family, 700, STYLED_NAME_SIZE);
    }

    /**
     * 이름 스타일의 색으로 {@code from} ~ {@code to} 사이를 칠합니다. 스타일이나 색이 없으면 {@code fallback}
     */
    private static Paint paint(NameStyle style, Color fallback, float from, float to) {
        if (style == null || style.colors().isEmpty()) {
            return fallback;
        }
        List<Color> colors = style.colors();
        if (!style.isGradient() || to - from < 1) {
            return colors.get(0);
        }
        float[] stops = new float[colors.size()];
        for (int i = 0; i < stops.length; i++) {
            stops[i] = i / (float) (stops.length - 1);
        }
        return new LinearGradientPaint(from, 0, to, 0, stops, colors.toArray(Color[]::new));
    }

    // ------------------------------------------------------------------ 도구

    private static float drawRight(Graphics2D g, String text, float right, float baseline, Color color) {
        float width = CardText.width(g, text, CAPTION);
        CardText.drawBaseline(g, text, right - width, baseline, CAPTION, color);
        return width;
    }

    /**
     * 따로 그려서 얹을 조각. 카드를 확대 · 축소해 그릴 때도 흐려지지 않도록 실제 픽셀 크기로 만듭니다.
     * {@link #graphics}로 그리고 {@link #draw}로 얹습니다.
     */
    private static BufferedImage layer(Graphics2D g, float width, float height) {
        double scale = scale(g);
        return new BufferedImage(Math.max(1, (int) Math.ceil(width * scale)), Math.max(1, (int) Math.ceil(height * scale)),
                BufferedImage.TYPE_INT_ARGB);
    }

    /** {@link #layer}에 카드와 같은 좌표 단위로 그리는 붓 */
    private static Graphics2D graphics(Graphics2D g, BufferedImage layer) {
        Graphics2D graphics = layer.createGraphics();
        CardDraw.quality(graphics);
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double scale = scale(g);
        graphics.scale(scale, scale);
        return graphics;
    }

    private static void draw(Graphics2D g, BufferedImage layer, float x, float y) {
        double scale = scale(g);
        AffineTransform at = AffineTransform.getTranslateInstance(x, y);
        at.scale(1 / scale, 1 / scale);
        g.drawImage(layer, at, null);
    }

    private static double scale(Graphics2D g) {
        return Math.max(0.01, g.getTransform().getScaleX());
    }
}
