import { epicTester } from '../../../test/epicTester';
import { FETCH_BRANCHES, FETCH_PARAMETERS } from '../../slices/jobs';
import { Job } from '../../slices/jobs/types';
import { loadBranchesEpics } from './loadBranchesEpics';
import { SET_SELECTED_JOB } from '../../slices/buildNow';

epicTester({ loadBranchesEpics: loadBranchesEpics[0] }, [
  {
    name: `map from SET_SELECTED_JOB to FETCH_BRANCHES`,
    hot: ['a', { a: SET_SELECTED_JOB({} as Job) }],
    output: ['a', { a: FETCH_BRANCHES('FROM_BUILD_NOW') }],
    state: { buildNow: { multibranch: true } },
  },
  {
    name: `not map from SET_SELECTED_JOB`,
    hot: ['a', { a: SET_SELECTED_JOB({} as Job) }],
    output: [''],
    state: { buildNow: { multibranch: false } },
  },
]);
epicTester({ loadBranchesEpics: loadBranchesEpics[1] }, [
  {
    name: `map from SET_SELECTED_JOB to FETCH_PARAMETERS`,
    hot: ['a', { a: SET_SELECTED_JOB({} as Job) }],
    output: ['a', { a: FETCH_PARAMETERS('FROM_BUILD_NOW') }],
    state: { buildNow: { multibranch: false } },
  },
  {
    name: `not map from SET_SELECTED_JOB`,
    hot: ['a', { a: SET_SELECTED_JOB({} as Job) }],
    output: [''],
    state: { buildNow: { multibranch: true } },
  },
]);
