import {
  mapActionsWithDifferentPayloads,
  mapActionsWithoutPayloads,
} from '../../helpers/mapEpicFactory';
import {
  FETCH_BRANCHES,
  FETCH_BRANCHES_REJECTED,
  FETCH_JOBS_BY_CONFIG,
  FETCH_PARAMETERS,
} from '../../slices/jobs';
import { FETCH_MILESTONES, FETCH_PRODUCTS } from '../../slices/launchpad';
import { SHOW_EDIT_TRIGGER_MODAL } from '../../slices/modals';
import {
  SET_TRIGGER_TARGET_BRANCH,
  SET_TRIGGER_TARGET_COMPONENT,
  SET_TRIGGER_TARGET_JOB,
} from '../../slices/triggers';

export const loadProductsEpic = mapActionsWithoutPayloads(SHOW_EDIT_TRIGGER_MODAL, FETCH_PRODUCTS);

export const loadMilestonesEpic = mapActionsWithDifferentPayloads(
  SHOW_EDIT_TRIGGER_MODAL,
  FETCH_MILESTONES,
  () => 20,
);

export const loadJobsEpic = mapActionsWithDifferentPayloads(
  SHOW_EDIT_TRIGGER_MODAL,
  FETCH_JOBS_BY_CONFIG,
  (_, state) => state.triggers.trigger.TargetConfigId,
  payload => Boolean(payload),
);

export const reloadJobsEpic = mapActionsWithDifferentPayloads(
  SET_TRIGGER_TARGET_COMPONENT,
  FETCH_JOBS_BY_CONFIG,
  (_, state) => state.triggers.trigger.TargetConfigId,
);

export const loadBranchesEpic = mapActionsWithDifferentPayloads(
  SHOW_EDIT_TRIGGER_MODAL,
  FETCH_BRANCHES,
  () => 'FROM_TRIGGER' as const,
  payload => Boolean(payload),
);

export const reloadBranchesEpic = mapActionsWithDifferentPayloads(
  SET_TRIGGER_TARGET_JOB,
  FETCH_BRANCHES,
  () => 'FROM_TRIGGER' as const,
);

export const loadParametersEpic = mapActionsWithDifferentPayloads(
  SHOW_EDIT_TRIGGER_MODAL,
  FETCH_PARAMETERS,
  () => 'FROM_TRIGGER' as const,
  payload => Boolean(payload),
);

export const reloadParametersEpic = mapActionsWithDifferentPayloads(
  FETCH_BRANCHES_REJECTED,
  FETCH_PARAMETERS,
  () => 'FROM_TRIGGER' as const,
);

export const reloadParameters2Epic = mapActionsWithDifferentPayloads(
  SET_TRIGGER_TARGET_BRANCH,
  FETCH_PARAMETERS,
  () => 'FROM_TRIGGER' as const,
);
