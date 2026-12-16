import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { FETCH_BUILD, FETCH_BUILD_FULFILLED, FETCH_BUILD_REJECTED } from '../../slices/build';
import { fetchBuildEpic } from './fetchBuildEpic';

ajaxGetEpicTester(
  { fetchBuildEpic },
  [
    {
      url:
        'Build/HighLevelBuildReport?productName=PRODUCT&componentName=COMPONENT' +
        '&componentVersion=VERSION&branch=BRANCH&buildNumber=BUILD',
      payload: {
        product: 'PRODUCT',
        component: 'COMPONENT',
        version: 'VERSION',
        branch: 'BRANCH',
        build: 'BUILD',
      },
    },
  ],
  FETCH_BUILD,
  FETCH_BUILD_FULFILLED,
  FETCH_BUILD_REJECTED,
);
