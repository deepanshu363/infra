import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_GITHUB_INSTANCES,
  FETCH_GITHUB_INSTANCES_FULFILLED,
  FETCH_GITHUB_INSTANCES_REJECTED,
} from '../../slices/jobs';
import { fetchGithubInstancesEpic } from './fetchGithubInstancesEpic';

ajaxGetEpicTester(
  { fetchGithubInstancesEpic },
  'GithubInstance/getAll',
  FETCH_GITHUB_INSTANCES,
  FETCH_GITHUB_INSTANCES_FULFILLED,
  FETCH_GITHUB_INSTANCES_REJECTED,
);
