export async function request(path, options) {
  const response = await fetch(`/api${path}`, options)
  if (!response.ok) throw new Error(`${path} ${response.status}`)
  return response.json()
}
