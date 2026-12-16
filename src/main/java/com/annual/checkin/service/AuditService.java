package com.annual.checkin.service;

import cn.dev33.satoken.stp.StpUtil;
import com.annual.checkin.entity.AuditLog;
import com.annual.checkin.mapper.AuditLogMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

/** 统一审计日志写入。所有导出/补签/审核/抽奖/作废操作都必须留痕。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogMapper auditLogMapper;
    private final ObjectMapper objectMapper;

    /** 记录一条审计日志。currentAdminId 为 null 时用 Sa-Token 当前登录 ID。 */
    public void record(String action, String target, Object detail, String ip) {
        try {
            AuditLog row = new AuditLog();
            Object loginId = StpUtil.getLoginIdDefaultNull();
            row.setAdminId(loginId == null ? null : Long.parseLong(loginId.toString()));
            row.setAction(action);
            row.setTarget(target == null ? null : trim(target, 128));
            row.setDetailJson(detail == null ? null : trim(objectMapper.writeValueAsString(detail), 2000));
            row.setIp(ip == null ? null : trim(ip, 45));
            auditLogMapper.insert(row);
        } catch (Exception e) {
            // 审计失败不能中断主业务，但必须记录，便于事后补查
            log.error("审计日志写入失败: action={}, target={}", action, target, e);
        }
    }

    public void record(String action, String target, Object detail) {
        record(action, target, detail, null);
    }

    private static String trim(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }
}
