import cookies from 'js-cookie';

export const getToken = () => {
  const token = cookies.get('AuthToken');
  if (token) {
    return decodeURIComponent(token);
  }
};

export const setToken = (value: string) => {
  cookies.set('AuthToken', encodeURIComponent(value), {
    path: '/',
    domain: import.meta.env.VITE_COOKIE_DOMAIN,
  });
};

export const deleteToken = () => {
  cookies.remove('AuthToken', { path: '/', domain: import.meta.env.VITE_COOKIE_DOMAIN });
};
