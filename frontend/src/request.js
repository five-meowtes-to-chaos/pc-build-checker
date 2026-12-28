export async function request(path, options) {
  const response = await fetch(`/api${path}`, options)
  if (!response.ok) throw Object.assign(new Error(`${path} ${response.status}`), { status: response.status })
  return response.json()
}
