import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_GITHUB_INSTANCES,
  FETCH_GITHUB_INSTANCES_FULFILLED,
  FETCH_GITHUB_INSTANCES_REJECTED,
} from '../../slices/jobs';

export const fetchGithubInstancesEpic = ajaxGetEpicFactory(
  'GithubInstance/getAll',
  FETCH_GITHUB_INSTANCES,
  FETCH_GITHUB_INSTANCES_FULFILLED,
  FETCH_GITHUB_INSTANCES_REJECTED,
);
