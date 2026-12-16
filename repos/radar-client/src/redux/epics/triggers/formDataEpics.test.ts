import { epicTester } from '../../../test/epicTester';
import {
  FETCH_BRANCHES,
  FETCH_BRANCHES_REJECTED,
  FETCH_JOBS_BY_CONFIG,
  FETCH_PARAMETERS,
} from '../../slices/jobs';
import { FETCH_MILESTONES, FETCH_PRODUCTS } from '../../slices/launchpad';
import {
  SET_TRIGGER_TARGET_BRANCH,
  SET_TRIGGER_TARGET_COMPONENT,
  SET_TRIGGER_TARGET_JOB,
} from '../../slices/triggers';
import { SHOW_EDIT_TRIGGER_MODAL } from '../../slices/modals';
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

epicTester({ loadProductsEpic }, [
  {
    name: 'should map from SHOW_EDIT_TRIGGER_MODAL to FETCH_PRODUCTS',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL() }],
    output: ['a', { a: FETCH_PRODUCTS() }],
  },
]);

epicTester({ loadMilestonesEpic }, [
  {
    name: 'should map from SHOW_EDIT_TRIGGER_MODAL to FETCH_MILESTONES',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL() }],
    output: ['a', { a: FETCH_MILESTONES(20) }],
  },
]);

epicTester({ loadJobsEpic }, [
  {
    name: 'should map from SHOW_EDIT_TRIGGER_MODAL to FETCH_JOBS_BY_CONFIG when editing',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL(1 as any) }],
    output: ['a', { a: FETCH_JOBS_BY_CONFIG(123) }],
    state: { triggers: { trigger: { TargetConfigId: 123 } } },
  },
  {
    name: 'should not map from SHOW_EDIT_TRIGGER_MODAL to FETCH_JOBS_BY_CONFIG when creating',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL() }],
    output: ['', {}],
    state: { triggers: { trigger: { TargetConfigId: 123 } } },
  },
]);

epicTester({ reloadJobsEpic }, [
  {
    name: 'should map from SET_TRIGGER_TARGET_COMPONENT to FETCH_JOBS_BY_CONFIG when editing',
    hot: ['a', { a: SET_TRIGGER_TARGET_COMPONENT('DUMMY') }],
    output: ['a', { a: FETCH_JOBS_BY_CONFIG(123) }],
    state: { triggers: { trigger: { TargetConfigId: 123 } } },
  },
]);

epicTester({ loadBranchesEpic }, [
  {
    name: 'should map from SHOW_EDIT_TRIGGER_MODAL to FETCH_BRANCHES when editing',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL(1 as any) }],
    output: ['a', { a: FETCH_BRANCHES('FROM_TRIGGER') }],
  },
  {
    name: 'should not map from SHOW_EDIT_TRIGGER_MODAL to FETCH_BRANCHES when creating',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL() }],
    output: ['', {}],
  },
]);

epicTester({ reloadBranchesEpic }, [
  {
    name: 'should map from SET_TRIGGER_TARGET_JOB to FETCH_BRANCHES when editing',
    hot: ['a', { a: SET_TRIGGER_TARGET_JOB('DUMMY') }],
    output: ['a', { a: FETCH_BRANCHES('FROM_TRIGGER') }],
  },
]);

epicTester({ loadParametersEpic }, [
  {
    name: 'should map from SHOW_EDIT_TRIGGER_MODAL to FETCH_PARAMETERS when editing',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL(1 as any) }],
    output: ['a', { a: FETCH_PARAMETERS('FROM_TRIGGER') }],
  },
  {
    name: 'should not map from SHOW_EDIT_TRIGGER_MODAL to FETCH_PARAMETERS when creating',
    hot: ['a', { a: SHOW_EDIT_TRIGGER_MODAL() }],
    output: ['', {}],
  },
]);

epicTester({ reloadParametersEpic }, [
  {
    name: 'should map from FETCH_BRANCHES_REJECTED to FETCH_PARAMETERS when editing',
    hot: ['a', { a: FETCH_BRANCHES_REJECTED('DUMMY') }],
    output: ['a', { a: FETCH_PARAMETERS('FROM_TRIGGER') }],
  },
]);

epicTester({ reloadParameters2Epic }, [
  {
    name: 'should map from SET_TRIGGER_TARGET_BRANCH to FETCH_PARAMETERS when editing',
    hot: ['a', { a: SET_TRIGGER_TARGET_BRANCH('DUMMY') }],
    output: ['a', { a: FETCH_PARAMETERS('FROM_TRIGGER') }],
  },
]);
