import { disableProductEpic } from './disableProductEpic';
import { favoriteProductEpic } from './favoriteProductEpic';
import { fetchProductEpic } from './fetchProductEpic';
import { reloadEpics } from './reloadEpics';
import { toastEpics } from './toastEpics';

export const productEpics = [
  disableProductEpic,
  favoriteProductEpic,
  fetchProductEpic,
  ...reloadEpics,
  ...toastEpics,
];
