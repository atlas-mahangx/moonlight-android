package com.limelight.utils;

import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.nvstream.http.NvHTTP;

/**
 * Pure-Java parser and formatter for user-supplied remote host addresses.
 * Supports IPv4, IPv4:port, hostname, hostname:port, [IPv6], [IPv6]:port, and bare IPv6 literals.
 */
public final class RemoteAddressHelper {
    private RemoteAddressHelper() {
    }

    public static ComputerDetails.AddressTuple parse(String rawInput) {
        if (rawInput == null) {
            throw new IllegalArgumentException("Address is empty");
        }

        String trimmed = trimAsciiWhitespace(rawInput);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Address is empty");
        }

        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch <= 0x20 || ch >= 0x7F) {
                throw new IllegalArgumentException("Invalid character in address");
            }
        }

        String host;
        int port;
        boolean isIpv6;

        if (trimmed.startsWith("[")) {
            int closingBracket = trimmed.indexOf(']');
            if (closingBracket < 0) {
                throw new IllegalArgumentException("Missing closing bracket for IPv6 address");
            }

            host = trimmed.substring(1, closingBracket);
            if (!isValidIpv6(host)) {
                throw new IllegalArgumentException("Invalid IPv6 address inside brackets");
            }
            isIpv6 = true;

            String remainder = trimmed.substring(closingBracket + 1);
            if (remainder.isEmpty()) {
                port = NvHTTP.DEFAULT_HTTP_PORT;
            } else if (remainder.startsWith(":")) {
                port = parsePort(remainder.substring(1));
            } else {
                throw new IllegalArgumentException("Unexpected trailing characters after IPv6 bracket");
            }
        } else {
            if (trimmed.indexOf('[') >= 0 || trimmed.indexOf(']') >= 0) {
                throw new IllegalArgumentException("Unexpected bracket in address");
            }

            int firstColon = trimmed.indexOf(':');
            int lastColon = trimmed.lastIndexOf(':');
            if (firstColon < 0) {
                host = trimmed;
                port = NvHTTP.DEFAULT_HTTP_PORT;
                isIpv6 = false;
            } else if (firstColon != lastColon) {
                // Bare IPv6 literal without brackets
                host = trimmed;
                port = NvHTTP.DEFAULT_HTTP_PORT;
                isIpv6 = true;
            } else {
                host = trimmed.substring(0, firstColon);
                if (host.isEmpty()) {
                    throw new IllegalArgumentException("Missing host before port");
                }
                port = parsePort(trimmed.substring(firstColon + 1));
                isIpv6 = false;
            }
        }

        if (isIpv6) {
            if (!isValidIpv6(host)) {
                throw new IllegalArgumentException("Invalid IPv6 address");
            }
        } else {
            if (!isValidHostnameOrIpv4(host)) {
                throw new IllegalArgumentException("Invalid host or IPv4 address");
            }
        }

        return new ComputerDetails.AddressTuple(host, port);
    }

    public static ComputerDetails.AddressTuple parseOrNull(String rawInput) {
        if (rawInput == null || trimAsciiWhitespace(rawInput).isEmpty()) {
            return null;
        }
        return parse(rawInput);
    }

    public static String format(ComputerDetails.AddressTuple tuple) {
        if (tuple == null) {
            return "";
        }
        return tuple.toString();
    }

    private static String trimAsciiWhitespace(String s) {
        int start = 0;
        int end = s.length();
        while (start < end && isAsciiWhitespace(s.charAt(start))) {
            start++;
        }
        while (end > start && isAsciiWhitespace(s.charAt(end - 1))) {
            end--;
        }
        return s.substring(start, end);
    }

    private static boolean isAsciiWhitespace(char ch) {
        return ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n';
    }

    private static boolean isValidHostnameOrIpv4(String host) {
        if (host.isEmpty() || host.length() > 253) {
            return false;
        }

        String[] labels = host.split("\\.", -1);
        boolean allNumeric = true;

        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63) {
                return false;
            }
            if (label.charAt(0) == '-' || label.charAt(label.length() - 1) == '-') {
                return false;
            }
            for (int i = 0; i < label.length(); i++) {
                char ch = label.charAt(i);
                boolean isDigit = ch >= '0' && ch <= '9';
                boolean isAlpha = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z');
                if (!isDigit && !isAlpha && ch != '-') {
                    return false;
                }
                if (!isDigit) {
                    allNumeric = false;
                }
            }
        }

        if (allNumeric) {
            return isValidIpv4(host);
        }

        return true;
    }

    private static boolean isValidIpv4(String addr) {
        String[] octets = addr.split("\\.", -1);
        if (octets.length != 4) {
            return false;
        }
        for (String octet : octets) {
            if (octet.isEmpty() || octet.length() > 3) {
                return false;
            }
            if (octet.length() > 1 && octet.charAt(0) == '0') {
                return false;
            }
            int value = 0;
            for (int i = 0; i < octet.length(); i++) {
                char ch = octet.charAt(i);
                if (ch < '0' || ch > '9') {
                    return false;
                }
                value = value * 10 + (ch - '0');
            }
            if (value > 255) {
                return false;
            }
        }
        return true;
    }

    private static boolean isValidIpv6(String addr) {
        if (addr.isEmpty() || addr.indexOf(':') < 0) {
            return false;
        }

        int doubleColonIdx = addr.indexOf("::");
        boolean hasDoubleColon = doubleColonIdx >= 0;
        if (hasDoubleColon && addr.indexOf("::", doubleColonIdx + 1) >= 0) {
            // Rejects both ":::" and multiple "::"
            return false;
        }

        int groupCount = 0;
        if (hasDoubleColon) {
            String left = addr.substring(0, doubleColonIdx);
            String right = addr.substring(doubleColonIdx + 2);

            if (!left.isEmpty()) {
                int leftGroups = countIpv6Groups(left, false);
                if (leftGroups < 0) {
                    return false;
                }
                groupCount += leftGroups;
            }
            if (!right.isEmpty()) {
                int rightGroups = countIpv6Groups(right, true);
                if (rightGroups < 0) {
                    return false;
                }
                groupCount += rightGroups;
            }
            return groupCount < 8;
        } else {
            groupCount = countIpv6Groups(addr, true);
            return groupCount == 8;
        }
    }

    private static int countIpv6Groups(String part, boolean allowIpv4Tail) {
        String[] segments = part.split(":", -1);
        int groups = 0;
        for (int i = 0; i < segments.length; i++) {
            String seg = segments[i];
            if (seg.isEmpty()) {
                return -1;
            }
            if (seg.indexOf('.') >= 0) {
                if (!allowIpv4Tail || i != segments.length - 1 || !isValidIpv4(seg)) {
                    return -1;
                }
                groups += 2;
            } else {
                if (seg.length() > 4) {
                    return -1;
                }
                for (int j = 0; j < seg.length(); j++) {
                    char ch = seg.charAt(j);
                    boolean isHex = (ch >= '0' && ch <= '9')
                            || (ch >= 'a' && ch <= 'f')
                            || (ch >= 'A' && ch <= 'F');
                    if (!isHex) {
                        return -1;
                    }
                }
                groups += 1;
            }
        }
        return groups;
    }

    private static int parsePort(String portStr) {
        if (portStr == null || portStr.isEmpty() || portStr.length() > 5) {
            throw new IllegalArgumentException("Invalid port");
        }
        if (portStr.length() > 1 && portStr.charAt(0) == '0') {
            throw new IllegalArgumentException("Port must not have leading zeros");
        }
        for (int i = 0; i < portStr.length(); i++) {
            char ch = portStr.charAt(i);
            if (ch < '0' || ch > '9') {
                throw new IllegalArgumentException("Port must be numeric");
            }
        }
        int port = Integer.parseInt(portStr);
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port out of range (1-65535)");
        }
        return port;
    }
}
