import { ActionWithPayloadParameter, createSimpleMapTest } from '../../../test/epicTestCreators';
import {
  ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
} from '../../slices/permissions';
import { epicTester } from '../../../test/epicTester';
import { FETCH_USER_PERMISSIONS } from '../../slices/user';
import { reloadUserPermissionsEpics } from './reloadUserPermissionsEpics';

const sources: ActionWithPayloadParameter[] = [
  { ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED },
  { ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED },
  { ADD_USERS_TO_GROUP },
  { REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED },
  { REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED },
  { REMOVE_USERS_FROM_GROUP_FULFILLED },
  { ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED },
  { ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED },
];

reloadUserPermissionsEpics.forEach((reloadUserPermissionsEpic, index) => {
  epicTester({ reloadUserPermissionsEpic }, [
    createSimpleMapTest(sources[index], { FETCH_USER_PERMISSIONS }),
  ]);
});
