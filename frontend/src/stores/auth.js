import { reactive } from 'vue'

const savedUser = localStorage.getItem('df_user')

export const authState = reactive({
  token: localStorage.getItem('df_token') || '',
  user: savedUser ? JSON.parse(savedUser) : null
})

export function setAuth(token, user) {
  authState.token = token
  authState.user = user
  localStorage.setItem('df_token', token)
  localStorage.setItem('df_user', JSON.stringify(user))
}

export function clearAuth() {
  authState.token = ''
  authState.user = null
  localStorage.removeItem('df_token')
  localStorage.removeItem('df_user')
}
