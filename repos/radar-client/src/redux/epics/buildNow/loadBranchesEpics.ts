import { FETCH_BRANCHES, FETCH_PARAMETERS } from '../../slices/jobs';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import { SET_SELECTED_JOB } from '../../slices/buildNow';

export const loadBranchesEpics = [
  mapActionsWithDifferentPayloads(
    SET_SELECTED_JOB,
    FETCH_BRANCHES,
    () => 'FROM_BUILD_NOW' as const,
    (_, state) => state.buildNow.multibranch,
  ),
  mapActionsWithDifferentPayloads(
    SET_SELECTED_JOB,
    FETCH_PARAMETERS,
    () => 'FROM_BUILD_NOW' as const,
    (_, state) => !state.buildNow.multibranch,
  ),
];
