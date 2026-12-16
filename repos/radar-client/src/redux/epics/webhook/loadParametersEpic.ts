import { FETCH_PARAMETERS } from '../../slices/jobs';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import { SET_BRANCH } from '../../slices/webhook';

/**
 * Load the list of parameters for a job when the user selects a branch.
 */
export const loadParametersEpic = mapActionsWithDifferentPayloads(
  SET_BRANCH,
  FETCH_PARAMETERS,
  () => 'FROM_WEBHOOK' as const,
);
