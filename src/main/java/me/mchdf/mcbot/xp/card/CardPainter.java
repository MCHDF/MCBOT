package me.mchdf.mcbot.xp.card;

import java.awt.Graphics2D;

/**
 * 테마 하나의 그리기.
 * <p>
 * 원점(0, 0)에서 {@link CardDraw#WIDTH} × {@link CardDraw#HEIGHT} 크기로 그립니다.
 * 모서리를 둥글게 자르는 것과 확대 · 축소는 부르는 쪽({@link XPCardRenderer})이 하므로
 * 여기서는 배경까지 포함해 직사각형 전체를 그리면 됩니다.
 * 넘겨받은 {@code Graphics2D}의 변환 · 클립은 끝날 때 원래대로 돌려놓아야 합니다.
 */
@FunctionalInterface
public interface CardPainter {

    void paint(Graphics2D g, CardData data);
}
