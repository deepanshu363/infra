import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  CREATE_COMPONENT_FULFILLED,
  CREATE_PRODUCT_FULFILLED,
  FETCH_PRODUCTS,
  UPDATE_VERSION_FULFILLED,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_PRODUCT_FULFILLED,
} from '../../slices/launchpad';
import { FETCH_NAVIGATION } from '../../slices/navigation';
import { reloadEpics } from './reloadEpics';

let index = 0;
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ CREATE_PRODUCT_FULFILLED }, { FETCH_PRODUCTS }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ CREATE_PRODUCT_FULFILLED }, { FETCH_NAVIGATION }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ CREATE_COMPONENT_FULFILLED }, { FETCH_PRODUCTS }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ CREATE_COMPONENT_FULFILLED }, { FETCH_NAVIGATION }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_PRODUCT_FULFILLED }, { FETCH_PRODUCTS }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_PRODUCT_FULFILLED }, { FETCH_NAVIGATION }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_COMPONENT_FULFILLED }, { FETCH_PRODUCTS }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_COMPONENT_FULFILLED }, { FETCH_NAVIGATION }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_VERSION_FULFILLED }, { FETCH_PRODUCTS }),
]);
epicTester({ reloadEpic: reloadEpics[index++] }, [
  createSimpleMapTest({ UPDATE_VERSION_FULFILLED }, { FETCH_NAVIGATION }),
]);
