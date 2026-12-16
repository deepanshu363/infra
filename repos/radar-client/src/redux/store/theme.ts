import { Middleware } from 'redux';
import { INIT_DARK_THEME, SET_DARK_THEME } from '../slices/theme';

export const theme: Middleware = store => next => action => {
  if (INIT_DARK_THEME.match(action)) {
    const theme = store.getState().theme;
    document.documentElement.setAttribute('data-bs-theme', theme ? 'dark' : 'light');
  } else if (SET_DARK_THEME.match(action)) {
    document.documentElement.setAttribute('data-bs-theme', action.payload ? 'dark' : 'light');
  }
  return next(action);
};
