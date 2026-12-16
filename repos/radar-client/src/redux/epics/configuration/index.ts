import { addBuildConfigurationValueToGroupEpic } from './addBuildConfigurationValueToGroupEpic';
import { createBuildConfigurationGroupEpic } from './createBuildConfigurationGroupEpic';
import { createBuildConfigurationValueEpic } from './createBuildConfigurationValueEpic';
import { deleteBuildConfigurationGroupEpic } from './deleteBuildConfigurationGroupEpic';
import { deleteBuildConfigurationValueEpic } from './deleteBuildConfigurationValueEpic';
import { fetchBuildConfigurationEpics } from './fetchBuildConfigurationEpics';
import { fetchBuildConfigurationGroupsEpic } from './fetchBuildConfigurationGroupsEpic';
import { fetchBuildConfigurationValuesEpic } from './fetchBuildConfigurationValuesEpic';
import { toastEpics } from './toastEpics';
import { removeBuildConfigurationValueFromGroupEpic } from './removeBuildConfigurationValueGroupEpics';
import { updateBuildConfigurationGroupEpic } from './updateBuildConfigurationGroupEpic';
import { updateBuildConfigurationValueEpic } from './updateBuildConfigurationValueEpic';

// Array of build configuration epics
export const buildConfigurationEpics = [
  addBuildConfigurationValueToGroupEpic,
  createBuildConfigurationGroupEpic,
  createBuildConfigurationValueEpic,
  deleteBuildConfigurationGroupEpic,
  deleteBuildConfigurationValueEpic,
  fetchBuildConfigurationGroupsEpic,
  fetchBuildConfigurationValuesEpic,
  removeBuildConfigurationValueFromGroupEpic,
  updateBuildConfigurationGroupEpic,
  updateBuildConfigurationValueEpic,
  ...fetchBuildConfigurationEpics,
  ...toastEpics,
];
