package com.g01.ticket.modules.ticket.query.util;

public final class PhoneMaskUtils {

    private PhoneMaskUtils() {
    }

    /**
     * 返回手机号中间四位打码后的值；不满足 11 位大陆手机号格式时只保留首尾少量字符，
     * 避免把非标准格式的完整号码原样返回。
     */
    public static String mask(String phone) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        String trimmed = phone.trim();
        if (trimmed.matches("\\d{11}")) {
            return trimmed.substring(0, 3) + "****" + trimmed.substring(7);
        }
        if (trimmed.length() <= 4) {
            return "****";
        }
        return trimmed.charAt(0) + "****" + trimmed.charAt(trimmed.length() - 1);
    }
}
