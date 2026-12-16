import { fetchNavigationEpic } from './fetchNavigationEpic';
import { filterFavoritesEpics } from './filterFavoritesEpics';
import { filterNavigationEpics } from './filterNavigationEpics';

export const navigationEpics = [
  fetchNavigationEpic,
  ...filterFavoritesEpics,
  ...filterNavigationEpics,
];
