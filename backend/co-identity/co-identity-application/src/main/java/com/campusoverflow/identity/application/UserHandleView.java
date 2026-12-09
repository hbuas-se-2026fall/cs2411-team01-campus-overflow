package com.campusoverflow.identity.application;

/** 轻量用户句柄：供 @昵称补全下拉使用，不返回邮箱等敏感字段。 */
public record UserHandleView(long id, String username, String displayName, boolean verified) {
}
