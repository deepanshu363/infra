import { epicTester } from '../../../test/epicTester';
import {
  ADD_PRODUCT_USERS_FULFILLED,
  REMOVE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_FULFILLED,
} from '../../slices/permissions';
import { FETCH_USER_PERMISSIONS } from '../../slices/user';
import { reloadUserPermissionsEpics } from './reloadUserPermissionsEpics';

const tests = [
  {
    yes: UPDATE_PRODUCT_USER_FULFILLED({ groupId: 0, productId: 0, userId: 123 }),
    no: UPDATE_PRODUCT_USER_FULFILLED({ groupId: 0, productId: 0, userId: 0 }),
  },
  {
    yes: ADD_PRODUCT_USERS_FULFILLED({ groupId: 0, productId: 0, userIds: [123] }),
    no: ADD_PRODUCT_USERS_FULFILLED({ groupId: 0, productId: 0, userIds: [0] }),
  },
  {
    yes: REMOVE_PRODUCT_USER_FULFILLED({ productId: 0, userIds: [123] }),
    no: REMOVE_PRODUCT_USER_FULFILLED({ productId: 0, userIds: [0] }),
  },
];

reloadUserPermissionsEpics.forEach((reloadUserPermissionsEpic, index) => {
  epicTester({ reloadUserPermissionsEpic }, [
    {
      name: 'reload when self ' + index,
      state: { permissions: { users: [{ name: 'DUmmy', id: 123 }] }, user: { username: 'duMMY' } },
      hot: ['a', { a: tests[index].yes }],
      output: ['a', { a: FETCH_USER_PERMISSIONS() }],
    },
    {
      name: 'not reload when self not in request ' + index,
      state: { permissions: { users: [{ name: 'DUmmy', id: 123 }] }, user: { username: 'duMMY' } },
      hot: ['a', { a: tests[index].no }],
      output: [''],
    },
    {
      name: 'not reload when cannot find self ' + index,
      state: { permissions: { users: [] }, user: { username: 'duMMY' } },
      hot: ['a', { a: tests[index].no }],
      output: [''],
    },
  ]);
});
