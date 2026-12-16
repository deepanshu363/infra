import { toastEpics } from './toastEpics';
import { updateCanKeepEpic } from './updateCanKeepEpic';
import { updateCanKeepFilterEpic } from './updateCanKeepFilterEpic';
import { updateVmSizeEpic } from '../products/updateVmSizeEpic';
import { updateVmSizeFilterEpic } from '../products/updateVmSizeFilterEpic';
import { updateActiveFlagEpic } from './updateActiveFlagEpic';
import { updateActiveFlagFilterEpic } from './updateActiveFlagFilterEpic';
import { reloadEpics } from './reloadEpics';

export const productsEpics = [
  updateCanKeepEpic,
  updateCanKeepFilterEpic,
  updateVmSizeEpic,
  updateVmSizeFilterEpic,
  updateActiveFlagEpic,
  updateActiveFlagFilterEpic,
  ...reloadEpics,
  ...toastEpics,
];
