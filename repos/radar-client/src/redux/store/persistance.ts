import { createDebouncedMiddleware } from './factory';
import { TOGGLE_FAVORITES, initialState } from '../slices/navigation';
import {
  SET_NAVIGATION_FILTER_TEXT,
  SET_NAVIGATION_WIDTH,
  TOGGLE_NAVIGATION,
} from '../slices/navigation';
import { SET_DARK_THEME } from '../slices/theme';

/**
 * Parses a string as a number or returns the default value, if the string cannot be parsed
 *
 * @param value The string value to parse
 * @param defaultValue The default value to use if the input cannot be parsed
 * @returns The parsed number
 */
export const str2int = (value: string | null | undefined, defaultValue: number) => {
  if (value === undefined || value === null || value === '') {
    return defaultValue;
  }
  const num = parseInt(value, 10);
  if (isNaN(num) || !isFinite(num)) {
    return defaultValue;
  }
  return num;
};

/**
 * Initial redux state. This could include a previously
 * saved navigation filter and width from `localStorage`
 */
export const getPreloadedState = () => ({
  navigation: {
    ...initialState,
    favorites: localStorage.getItem('navigation-favorites') == 'true',
    filter: localStorage.getItem('navigation-filter') || initialState.filter,
    width: str2int(localStorage.getItem('navigation-width'), initialState.width),
  },
  theme: Boolean(localStorage.getItem('dark-mode') === 'true'),
});

export const getPersistanceMiddlewares = () => [
  // Saves the navigation filter
  createDebouncedMiddleware([SET_NAVIGATION_FILTER_TEXT], store => {
    localStorage.setItem('navigation-filter', store.getState().navigation.filter);
  }),
  // Saves the navigation width
  createDebouncedMiddleware([SET_NAVIGATION_WIDTH, TOGGLE_NAVIGATION], store => {
    localStorage.setItem('navigation-width', String(store.getState().navigation.width));
  }),
  // Saves the favorites display status
  createDebouncedMiddleware([TOGGLE_FAVORITES], store => {
    localStorage.setItem('navigation-favorites', String(store.getState().navigation.favorites));
  }),
  // Saves the dark mode setting
  createDebouncedMiddleware([SET_DARK_THEME], store => {
    localStorage.setItem('dark-mode', String(store.getState().theme));
  }),
];
