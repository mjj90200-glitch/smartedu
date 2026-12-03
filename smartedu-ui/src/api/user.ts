import { get, post } from '@/utils/request'

// 获取当前用户信息
export function getCurrentUserInfo() {
  return get('/user/info')
}

// 修改密码
export function changePassword(data: { oldPassword: string; newPassword: string }) {
  return post('/user/change-password', data)
}

// 上传头像
export function uploadAvatar(formData: FormData) {
  return post('/user/avatar', formData, {
    headers: {
      'Content-Type': 'multipart/form-data'
    }
  })
}
