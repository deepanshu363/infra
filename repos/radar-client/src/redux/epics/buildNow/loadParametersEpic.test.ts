import { epicTester } from '../../../test/epicTester';
import { FETCH_PARAMETERS } from '../../slices/jobs';
import { SET_SELECTED_BRANCH } from '../../slices/buildNow';
import { loadParametersEpic } from './loadParametersEpic';

epicTester({ loadParametersEpic }, [
  {
    name: `map from SET_SELECTED_BRANCH to FETCH_PARAMETERS`,
    hot: ['a', { a: SET_SELECTED_BRANCH('DUMMY') }],
    output: ['a', { a: FETCH_PARAMETERS('FROM_BUILD_NOW') }],
  },
]);
