package com.adput.mall.auth;

import com.adput.common.constant.UserType;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 标注接口所需用户类型，由 {@link MallAuthInterceptor} 校验。 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireUserType {

    UserType[] value();
}
