import request from './request'

export interface LoginParams {
  username: string
  password: string
}

export interface UserInfo {
  id: number
  username: string
  realName: string
  role: string
}

export interface RegisterParams {
  username: string
  password: string
  realName?: string
  email?: string
  phone?: string
}

export interface LoginResult {
  token: string
  userInfo: UserInfo
}

export function loginApi(params: LoginParams): Promise<LoginResult> {
  return request.post('/api/auth/login', params)
}

export function registerApi(params: RegisterParams): Promise<UserInfo> {
  return request.post('/api/auth/register', params)
}

export function changePasswordApi(params: { oldPassword: string; newPassword: string }): Promise<void> {
  return request.put('/api/auth/password', params)
}

export function getUserInfoApi(): Promise<UserInfo> {
  return request.get('/api/auth/userinfo')
}

export function logoutApi(): Promise<void> {
  return request.post('/api/auth/logout')
}
