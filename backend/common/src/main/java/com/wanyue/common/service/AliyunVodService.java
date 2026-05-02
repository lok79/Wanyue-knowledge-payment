package com.wanyue.common.service;

import com.aliyuncs.DefaultAcsClient;
import com.aliyuncs.exceptions.ClientException;
import com.aliyuncs.profile.DefaultProfile;
import com.aliyuncs.vod.model.v20170321.CreateUploadVideoRequest;
import com.aliyuncs.vod.model.v20170321.CreateUploadVideoResponse;
import com.aliyuncs.vod.model.v20170321.GetPlayInfoRequest;
import com.aliyuncs.vod.model.v20170321.GetPlayInfoResponse;
import com.aliyuncs.vod.model.v20170321.GetVideoPlayAuthRequest;
import com.aliyuncs.vod.model.v20170321.GetVideoPlayAuthResponse;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wanyue.common.api.AppException;
import com.wanyue.common.api.ErrorCodes;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PutObjectRequest;

@Service
public class AliyunVodService {
    private final VodProperties vodProperties;
    private final ObjectMapper objectMapper;

    public AliyunVodService(VodProperties vodProperties, ObjectMapper objectMapper) {
        this.vodProperties = vodProperties;
        this.objectMapper = objectMapper;
    }

    public String getVideoPlayAuth(String videoId) {
        ensureConfigured();
        if (videoId == null || videoId.isBlank()) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前课时未配置阿里云 VOD 视频 ID");
        }
        try {
            DefaultAcsClient client = createVodClient();
            GetVideoPlayAuthRequest request = new GetVideoPlayAuthRequest();
            request.setVideoId(videoId.trim());
            if (vodProperties.getPlayAuthExpireSeconds() > 0) {
                request.setAuthInfoTimeout((long) vodProperties.getPlayAuthExpireSeconds());
            }
            GetVideoPlayAuthResponse response = client.getAcsResponse(request);
            String playAuth = response.getPlayAuth();
            if (playAuth == null || playAuth.isBlank()) {
                throw new AppException(ErrorCodes.VOD_PLAYAUTH_FAILED, "阿里云未返回播放凭证，请检查视频状态。", HttpStatus.INTERNAL_SERVER_ERROR);
            }
            return playAuth;
        } catch (ClientException ex) {
            String message = ex.getErrMsg() == null || ex.getErrMsg().isBlank()
                    ? "获取阿里云播放凭证失败，请检查视频 ID、区域和 AccessKey 配置。"
                    : "获取阿里云播放凭证失败：" + ex.getErrMsg();
            throw new AppException(ErrorCodes.VOD_PLAYAUTH_FAILED, message, HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    public String getVideoPlayUrl(String videoId) {
        ensureConfigured();
        if (videoId == null || videoId.isBlank()) {
            throw AppException.badRequest(ErrorCodes.COURSE_LESSON_INVALID, "当前课时未配置阿里云 VOD 视频 ID");
        }
        try {
            DefaultAcsClient client = createVodClient();
            GetPlayInfoRequest request = new GetPlayInfoRequest();
            request.setVideoId(videoId.trim());
            GetPlayInfoResponse response = client.getAcsResponse(request);
            var playInfoList = response.getPlayInfoList();
            if (playInfoList == null || playInfoList.isEmpty()) {
                return null;
            }
            String firstPlayableUrl = null;
            String mp4Url = null;
            for (GetPlayInfoResponse.PlayInfo item : playInfoList) {
                if (item == null || item.getPlayURL() == null || item.getPlayURL().isBlank()) {
                    continue;
                }
                String playUrl = item.getPlayURL().trim();
                if (firstPlayableUrl == null) {
                    firstPlayableUrl = playUrl;
                }
                String format = item.getFormat() == null ? "" : item.getFormat().trim().toLowerCase();
                if ("m3u8".equals(format)) {
                    return playUrl;
                }
                if (mp4Url == null && "mp4".equals(format)) {
                    mp4Url = playUrl;
                }
            }
            if (mp4Url != null) {
                return mp4Url;
            }
            return firstPlayableUrl;
        } catch (ClientException ex) {
            return null;
        }
    }

    public VideoUploadResult uploadVideo(String title, String fileName, String contentType, long contentLength, InputStream inputStream) {
        ensureConfigured();
        try {
            DefaultAcsClient client = createVodClient();
            CreateUploadVideoRequest request = new CreateUploadVideoRequest();
            request.setTitle(normalizeTitle(title, fileName));
            request.setFileName(normalizeFileName(fileName));
            CreateUploadVideoResponse response = client.getAcsResponse(request);
            UploadAddress uploadAddress = decodeUploadAddress(response.getUploadAddress());
            UploadAuth uploadAuth = decodeUploadAuth(response.getUploadAuth());
            ObjectMetadata metadata = new ObjectMetadata();
            if (contentLength > 0) {
                metadata.setContentLength(contentLength);
            }
            if (contentType != null && !contentType.isBlank()) {
                metadata.setContentType(contentType.trim());
            }
            OSS ossClient = new OSSClientBuilder().build(
                    uploadAddress.endpoint(),
                    uploadAuth.accessKeyId(),
                    uploadAuth.accessKeySecret(),
                    uploadAuth.securityToken()
            );
            try {
                PutObjectRequest putObjectRequest = new PutObjectRequest(
                        uploadAddress.bucket(),
                        uploadAddress.objectKey(),
                        inputStream,
                        metadata
                );
                ossClient.putObject(putObjectRequest);
            } finally {
                ossClient.shutdown();
            }
            return new VideoUploadResult(response.getVideoId(), request.getFileName(), request.getTitle());
        } catch (ClientException ex) {
            String message = ex.getErrMsg() == null || ex.getErrMsg().isBlank()
                    ? "上传阿里云 VOD 失败，请检查视频点播配置。"
                    : "上传阿里云 VOD 失败：" + ex.getErrMsg();
            throw new AppException(ErrorCodes.VOD_UPLOAD_FAILED, message, HttpStatus.INTERNAL_SERVER_ERROR);
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException(ErrorCodes.VOD_UPLOAD_FAILED, "上传阿里云 VOD 失败：" + ex.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private DefaultAcsClient createVodClient() {
        DefaultProfile profile = DefaultProfile.getProfile(
                vodProperties.getRegionId(),
                vodProperties.getAccessKeyId(),
                vodProperties.getAccessKeySecret()
        );
        return new DefaultAcsClient(profile);
    }

    private void ensureConfigured() {
        if (!vodProperties.configured()) {
            throw new AppException(ErrorCodes.VOD_NOT_CONFIGURED, "阿里云视频点播配置不完整，请先配置 AccessKey。", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private String normalizeTitle(String title, String fileName) {
        String source = title == null || title.isBlank() ? fileName : title.trim();
        if (source == null || source.isBlank()) {
            return "lesson-video-" + System.currentTimeMillis();
        }
        int dotIndex = source.lastIndexOf('.');
        String normalized = dotIndex > 0 ? source.substring(0, dotIndex) : source;
        if (normalized.length() > 128) {
            return normalized.substring(0, 128);
        }
        return normalized;
    }

    private String normalizeFileName(String fileName) {
        String normalized = fileName == null ? "" : fileName.trim();
        if (normalized.isBlank()) {
            return "lesson-video-" + System.currentTimeMillis() + ".mp4";
        }
        return normalized.replace("\\", "_").replace("/", "_");
    }

    private UploadAddress decodeUploadAddress(String encoded) {
        try {
            Map<String, String> payload = decodeBase64Json(encoded);
            return new UploadAddress(
                    requiredField(payload, "Endpoint"),
                    requiredField(payload, "Bucket"),
                    requiredField(payload, "FileName")
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException(ErrorCodes.VOD_UPLOAD_FAILED, "解析阿里云上传地址失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private UploadAuth decodeUploadAuth(String encoded) {
        try {
            Map<String, String> payload = decodeBase64Json(encoded);
            return new UploadAuth(
                    requiredField(payload, "AccessKeyId"),
                    requiredField(payload, "AccessKeySecret"),
                    requiredField(payload, "SecurityToken")
            );
        } catch (AppException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new AppException(ErrorCodes.VOD_UPLOAD_FAILED, "解析阿里云上传凭证失败", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private Map<String, String> decodeBase64Json(String encoded) throws Exception {
        if (encoded == null || encoded.isBlank()) {
            throw new AppException(ErrorCodes.VOD_UPLOAD_FAILED, "阿里云未返回上传凭证", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        String json = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
        return objectMapper.readValue(json, new TypeReference<Map<String, String>>() {
        });
    }

    private String requiredField(Map<String, String> payload, String key) {
        String value = payload.get(key);
        if (value == null || value.isBlank()) {
            throw new AppException(ErrorCodes.VOD_UPLOAD_FAILED, "阿里云上传参数缺失：" + key, HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return value.trim();
    }

    public record VideoUploadResult(
            String videoId,
            String fileName,
            String title
    ) {
    }

    private record UploadAddress(
            String endpoint,
            String bucket,
            String objectKey
    ) {
    }

    private record UploadAuth(
            String accessKeyId,
            String accessKeySecret,
            String securityToken
    ) {
    }
}
