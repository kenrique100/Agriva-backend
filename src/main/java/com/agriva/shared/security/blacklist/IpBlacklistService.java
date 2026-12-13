package com.agriva.shared.security.blacklist;

public interface IpBlacklistService {

    boolean isBlocked(String ip);

    long blockRemainingSeconds(String ip);

    void recordFailure(String ip);

    void clearFailures(String ip);
}