import { FETCH_PARAMETERS } from '../../slices/jobs';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import { SET_SELECTED_BRANCH } from '../../slices/buildNow';

export const loadParametersEpic = mapActionsWithDifferentPayloads(
  SET_SELECTED_BRANCH,
  FETCH_PARAMETERS,
  () => 'FROM_BUILD_NOW' as const,
);
