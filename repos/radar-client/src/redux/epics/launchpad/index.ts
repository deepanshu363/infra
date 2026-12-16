import { createComponentEpic } from './createComponentEpic';
import { createProductEpic } from './createProductEpic';
import { fetchMilestonesEpic } from './fetchMilestonesEpic';
import { fetchProductsEpic } from './fetchProductsEpic';
import { toastEpics } from './toastEpics';
import { reloadEpics } from './reloadEpics';
import { updateComponentEpic } from './updateComponentEpic';
import { updateProductEpic } from './updateProductEpic';
import { updateVersionEpic } from './updateVersionEpic';

export const launchpadEpics = [
  createComponentEpic,
  createProductEpic,
  fetchMilestonesEpic,
  fetchProductsEpic,
  updateComponentEpic,
  updateProductEpic,
  updateVersionEpic,
  ...toastEpics,
  ...reloadEpics,
];
