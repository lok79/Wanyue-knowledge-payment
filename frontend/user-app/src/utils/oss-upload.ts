import { createOssPolicy } from '@/api/file'
import { ApiError } from '@/api/http'

export interface LocalUploadFile {
  path: string
  size?: number
  name?: string
}

export interface UploadFileOptions {
  scene: string
  file: LocalUploadFile
  onProgress?: (progress: number) => void
}

export interface UploadImagesOptions {
  scene: string
  files: LocalUploadFile[]
  maxSizeMB?: number
  onFileProgress?: (index: number, progress: number) => void
}

export async function uploadImageToOss(options: UploadFileOptions) {
  const fileName = options.file.name || extractFileName(options.file.path)
  const policy = await createOssPolicy({
    scene: options.scene,
    fileName,
    contentType: inferContentType(fileName),
  })
  await uploadWithPolicy(policy.host, options.file.path, {
    key: policy.objectKey,
    policy: policy.policy,
    OSSAccessKeyId: policy.accessKeyId,
    signature: policy.signature,
    success_action_status: policy.successActionStatus,
  }, options.onProgress)
  return policy.publicUrl
}

export async function uploadImagesToOss(options: UploadImagesOptions) {
  const maxSizeBytes = (options.maxSizeMB || 10) * 1024 * 1024
  const urls: string[] = []
  for (let index = 0; index < options.files.length; index += 1) {
    const file = options.files[index]
    if (file.size && file.size > maxSizeBytes) {
      throw new ApiError('B0304', `第 ${index + 1} 张图片超过 ${options.maxSizeMB || 10}MB`)
    }
    const url = await uploadImageToOss({
      scene: options.scene,
      file,
      onProgress: (progress) => options.onFileProgress?.(index, progress),
    })
    urls.push(url)
  }
  return urls
}

function uploadWithPolicy(
  host: string,
  filePath: string,
  formData: Record<string, string>,
  onProgress?: (progress: number) => void,
) {
  return new Promise<void>((resolve, reject) => {
    const task = uni.uploadFile({
      url: host,
      name: 'file',
      filePath,
      formData,
      success: (result) => {
        const statusCode = result.statusCode || 0
        if (statusCode >= 200 && statusCode < 300) {
          onProgress?.(100)
          resolve()
          return
        }
        reject(new ApiError('B0305', `OSS 上传失败，状态码 ${statusCode}`))
      },
      fail: () => {
        reject(new ApiError('B0305', 'OSS 上传失败，请检查网络或 Bucket CORS 配置'))
      },
    })
    task.onProgressUpdate?.((event) => {
      onProgress?.(event.progress)
    })
  })
}

function extractFileName(path: string) {
  const normalized = path.replace(/\\/g, '/')
  const name = normalized.slice(normalized.lastIndexOf('/') + 1)
  return name || `image-${Date.now()}.jpg`
}

function inferContentType(fileName: string) {
  const extension = fileName.split('.').pop()?.toLowerCase()
  switch (extension) {
    case 'jpg':
    case 'jpeg':
      return 'image/jpeg'
    case 'png':
      return 'image/png'
    case 'webp':
      return 'image/webp'
    case 'gif':
      return 'image/gif'
    default:
      return 'application/octet-stream'
  }
}
