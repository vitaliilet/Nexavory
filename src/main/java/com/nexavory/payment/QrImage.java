package com.nexavory.payment;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.WriterException;
public final class QrImage {
    private QrImage(){}
    public static String svg(String payload){
        try {
            var matrix=new QRCodeWriter().encode(payload,BarcodeFormat.QR_CODE,240,240);
            var path=new StringBuilder();
            for(int y=0;y<matrix.getHeight();y++) for(int x=0;x<matrix.getWidth();x++) if(matrix.get(x,y))path.append("M").append(x).append(' ').append(y).append("h1v1h-1z");
            return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 240 240\" width=\"240\" height=\"240\" shape-rendering=\"crispEdges\"><rect width=\"240\" height=\"240\" fill=\"white\"/><path fill=\"black\" d=\""+path+"\"/></svg>";
        } catch(WriterException e){throw new IllegalStateException("QR generation failed",e);}
    }
}
