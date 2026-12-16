import { createTriggerEpic } from './createTriggerEpic';
import { deleteTriggerEpic } from './deleteTriggerEpic';
import { fetchTriggersEpic } from './fetchTriggersEpic';
import {
  loadBranchesEpic,
  loadJobsEpic,
  loadMilestonesEpic,
  loadParametersEpic,
  loadProductsEpic,
  reloadBranchesEpic,
  reloadJobsEpic,
  reloadParameters2Epic,
  reloadParametersEpic,
} from './formDataEpics';
import { toastEpics } from './toastEpics';
import { updateTriggerEpic } from './updateTriggerEpic';

export const triggersEpics = [
  createTriggerEpic,
  deleteTriggerEpic,
  fetchTriggersEpic,
  loadBranchesEpic,
  loadJobsEpic,
  loadMilestonesEpic,
  loadParametersEpic,
  loadProductsEpic,
  reloadBranchesEpic,
  reloadJobsEpic,
  reloadParametersEpic,
  reloadParameters2Epic,
  updateTriggerEpic,
  ...toastEpics,
];
