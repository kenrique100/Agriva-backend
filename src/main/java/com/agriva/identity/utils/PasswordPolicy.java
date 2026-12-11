package com.agriva.identity.utils;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Getter
@Component
public class PasswordPolicy {

    @Value("${agriva.security.password.min-length:12}")
    private int minLength;

    @Value("${agriva.security.password.max-length:100}")
    private int maxLength;

    @Value("${agriva.security.password.check-hibp:true}")
    private boolean checkHibp;

    @Value("${agriva.security.password.require-symbol:true}")
    private boolean requireSymbol;
}