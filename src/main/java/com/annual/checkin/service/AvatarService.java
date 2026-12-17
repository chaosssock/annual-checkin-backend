package com.annual.checkin.service;

import com.annual.checkin.common.BizException;
import com.annual.checkin.common.ErrorCode;
import com.annual.checkin.entity.Employee;
import com.annual.checkin.mapper.EmployeeMapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** 员工端头像：校验 → 重编码剥 EXIF → 落盘 → 置 pending 待审核。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvatarService {

    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int SIDE = 256;
    private static final Set<String> ALLOWED_CONTENT_TYPE = Set.of(
            "image/jpeg", "image/png", "image/webp");

    private final EmployeeMapper employeeMapper;

    @Value("${app.avatar.dir:./data/avatars}")
    private String dir;

    @PostConstruct
    public void init() throws IOException {
        Files.createDirectories(baseDir());
    }

    /**
     * 上传头像。返回相对 URL（/avatars/{filename}）。
     * Thumbnailator 从输入流重编码为 JPEG，只写像素，天然剥离 EXIF 与位置信息。
     */
    public String upload(Long employeeId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.BAD_FILE_TYPE);
        }
        String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_CONTENT_TYPE.contains(ct)) {
            throw new BizException(ErrorCode.BAD_FILE_TYPE);
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE);
        }

        String filename = "emp_" + employeeId + "_" + UUID.randomUUID().toString().replace("-", "") + ".jpg";
        Path dest = baseDir().resolve(filename);
        try {
            Thumbnails.of(file.getInputStream())
                    .size(SIDE, SIDE)
                    .outputFormat("jpg")
                    .outputQuality(0.9)
                    .toFile(dest.toFile());
        } catch (IOException | RuntimeException e) {
            log.warn("头像重编码失败: {}", e.getMessage());
            throw new BizException(ErrorCode.BAD_IMAGE);
        }

        // 先落盘再更新 DB；DB 更新失败留下孤儿文件，可接受（审核列表不展示）
        String url = "/avatars/" + filename;
        // 重新上传要清空旧的驳回原因/审核人，null 字段必须显式 set（updateById 会忽略 null）
        employeeMapper.update(null, new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, employeeId)
                .set(Employee::getAvatarUrl, url)
                .set(Employee::getAvatarStatus, "pending")
                .set(Employee::getAvatarRejectReason, null)
                .set(Employee::getAvatarReviewedBy, null)
                .set(Employee::getAvatarReviewedAt, null)
                .set(Employee::getAvatarUploadedAt, LocalDateTime.now()));
        return url;
    }

    /** 撤销头像：清空状态并删除物理文件（best-effort）。 */
    public void revoke(Long employeeId) {
        Employee emp = employeeMapper.selectById(employeeId);
        if (emp == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        String oldUrl = emp.getAvatarUrl();
        // updateById 默认忽略 null 字段，撤销必须显式置空，故用 LambdaUpdateWrapper
        employeeMapper.update(null, new LambdaUpdateWrapper<Employee>()
                .eq(Employee::getId, employeeId)
                .set(Employee::getAvatarUrl, null)
                .set(Employee::getAvatarStatus, "none")
                .set(Employee::getAvatarRejectReason, null)
                .set(Employee::getAvatarReviewedBy, null)
                .set(Employee::getAvatarReviewedAt, null));
        if (oldUrl != null && oldUrl.startsWith("/avatars/")) {
            try {
                Files.deleteIfExists(baseDir().resolve(oldUrl.substring("/avatars/".length())));
            } catch (IOException ignored) {
                // 撤销以 DB 状态为准，物理文件删除失败不影响业务
            }
        }
    }

    private Path baseDir() {
        return Paths.get(dir).toAbsolutePath().normalize();
    }
}
