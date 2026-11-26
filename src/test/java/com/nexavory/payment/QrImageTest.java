package com.nexavory.payment;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class QrImageTest {
    @Test void generatesSvg(){String svg=QrImage.svg("nexavory:pay:123");assertTrue(svg.startsWith("<svg"));assertTrue(svg.contains("<path"));assertTrue(svg.endsWith("</svg>"));}
}
