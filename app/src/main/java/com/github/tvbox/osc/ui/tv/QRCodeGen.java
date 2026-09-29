package com.github.tvbox.osc.ui.tv;

import android.graphics.Bitmap;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.HashMap;
import java.util.Map;

/**
 * @author pj567
 * @date :2021/1/5
 * @description:
 */
public class QRCodeGen {
    public static Bitmap generateBitmap(String content, int width, int height, int padding) {
        QRCodeWriter qrCodeWriter = new QRCodeWriter();
        Map<EncodeHintType, Object> hints = new HashMap<>();
        hints.put(EncodeHintType.CHARACTER_SET, "utf-8");
        hints.put(EncodeHintType.MARGIN, padding);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        try {
            BitMatrix encode = qrCodeWriter.encode(content, BarcodeFormat.QR_CODE, width, height, hints);
            // 注意：zxing 返回的矩阵实际尺寸可能大于请求尺寸（内容较长时），
            // 必须按矩阵的真实宽高生成位图，否则二维码会被裁剪/压缩导致无法扫描
            int matrixWidth = encode.getWidth();
            int matrixHeight = encode.getHeight();
            int[] pixels = new int[matrixWidth * matrixHeight];
            for (int i = 0; i < matrixHeight; i++) {
                for (int j = 0; j < matrixWidth; j++) {
                    if (encode.get(j, i)) {
                        pixels[i * matrixWidth + j] = 0xff000000;
                    } else {
                        pixels[i * matrixWidth + j] = 0xffffffff;
                    }
                }
            }
            // 保持 1:1 正方形，黑白点不拉伸不模糊
            return Bitmap.createBitmap(pixels, 0, matrixWidth, matrixWidth, matrixHeight, Bitmap.Config.ARGB_8888);
        } catch (WriterException e) {
            e.printStackTrace();
        }
        return null;
    }

    public static Bitmap generateBitmap(String content, int width, int height) {
        return generateBitmap(content, width, height, 0);
    }
}
