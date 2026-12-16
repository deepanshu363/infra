import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { HIDE_MODAL, SHOW_EDIT_PERMISSION_GROUP_MODAL } from '../modals';
import {
  sortProductUsers,
  updateGroupName,
  updatePermissionsCount,
  updateUsersCount,
} from './helpers';
import {
  AddProductUserRequest,
  AllPermissions,
  PermissionGroup,
  PermissionsState,
  RemoveProductUserRequest,
  UpdateProductUserRequest,
  User,
} from './types';

const newGroup = {
  id: 0,
  name: '',
  restricted: false,
  permissions: 0,
  users: 0,
};

export const initialState: PermissionsState = {
  productId: 0,
  managing: false,
  error: '',
  groups: {
    ProductGroups: [],
    UserGroups: [],
  },
  users: [],
  permissions: [],
  fetchingPermissions: false,
  fetchingGroup: false,
  fetchingGroupError: '',
  productUsers: [],
  active: {
    users: [],
    permissions: [],
  },
  type: 'User',
  mode: 'Edit',
  form: newGroup,
  filters: {
    available: '',
    active: '',
  },
  selected: {
    available: [],
    active: [],
  },
};

export const slice = createSlice({
  name: 'permissions',
  initialState,
  reducers: {
    FETCH_ALL_PERMISSIONS: (state, action: PayloadAction<number>) => {
      state.fetchingPermissions = true;
      if (action.payload !== state.productId) {
        state.permissions = [];
        state.productUsers = [];
        state.users = [];
        state.groups = {
          ProductGroups: [],
          UserGroups: [],
        };
        state.productId = action.payload;
      }
    },
    FETCH_ALL_PERMISSIONS_FULFILLED: (state, action: PayloadAction<AllPermissions>) => {
      state.fetchingPermissions = false;
      state.permissions = action.payload.Permissions;
      state.productUsers = action.payload.Product ?? [];
      state.users = action.payload.Users;
      state.groups = action.payload.Groups;
    },
    FETCH_ALL_PERMISSIONS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingPermissions = false;
      state.error = action.payload;
    },
    FETCH_PRODUCT_GROUP: (state, _: PayloadAction<number>) => {
      state.fetchingGroup = true;
      state.fetchingGroupError = '';
    },
    FETCH_PRODUCT_GROUP_FULFILLED: (
      state,
      action: PayloadAction<PermissionGroup<string[], never>>,
    ) => {
      state.fetchingGroup = false;
      state.group = action.payload;
      state.active.permissions = action.payload.permissions;
      state.active.users = [];
    },
    FETCH_PRODUCT_GROUP_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingGroup = false;
      state.fetchingGroupError = action.payload;
    },
    FETCH_USER_GROUP: (state, _: PayloadAction<number>) => {
      state.fetchingGroup = true;
      state.fetchingGroupError = '';
    },
    FETCH_USER_GROUP_FULFILLED: (
      state,
      action: PayloadAction<PermissionGroup<string[], User[]>>,
    ) => {
      state.fetchingGroup = false;
      state.group = action.payload;
      state.active.permissions = action.payload.permissions;
      if (action.payload.users) {
        state.active.users = action.payload.users;
      } else {
        state.active.users = [];
      }
    },
    FETCH_USER_GROUP_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingGroup = false;
      state.fetchingGroupError = action.payload;
    },
    SET_PERMISSION_GROUP_NAME: (state, action: PayloadAction<string>) => {
      state.form.name = action.payload;
    },
    CREATE_PRODUCT_GROUP: state => {
      state.managing = true;
    },
    CREATE_PRODUCT_GROUP_FULFILLED: (state, action: PayloadAction<number>) => {
      state.managing = false;
      state.groups.ProductGroups.push({
        ...state.form,
        id: action.payload,
        users: undefined,
      });
    },
    CREATE_PRODUCT_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    CREATE_USER_GROUP: state => {
      state.managing = true;
    },
    CREATE_USER_GROUP_FULFILLED: (state, action: PayloadAction<number>) => {
      state.managing = false;
      state.groups.UserGroups.push({
        ...state.form,
        id: action.payload,
      });
    },
    CREATE_USER_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    EDIT_PRODUCT_GROUP: state => {
      state.managing = true;
    },
    EDIT_PRODUCT_GROUP_FULFILLED: state => {
      state.managing = false;
      state.groups.ProductGroups = updateGroupName(
        state.groups.ProductGroups,
        state.form.id,
        state.form.name,
      );
    },
    EDIT_PRODUCT_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    EDIT_USER_GROUP: state => {
      state.managing = true;
    },
    EDIT_USER_GROUP_FULFILLED: state => {
      state.managing = false;
      state.groups.UserGroups = updateGroupName(
        state.groups.UserGroups,
        state.form.id,
        state.form.name,
      );
    },
    EDIT_USER_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_PRODUCT_GROUP: (state, _: PayloadAction<number>) => {
      state.managing = true;
    },
    DELETE_PRODUCT_GROUP_FULFILLED: (state, action: PayloadAction<number>) => {
      state.managing = false;
      state.groups.ProductGroups = state.groups.ProductGroups.filter(g => g.id !== action.payload);
    },
    DELETE_PRODUCT_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_USER_GROUP: (state, _: PayloadAction<number>) => {
      state.managing = true;
    },
    DELETE_USER_GROUP_FULFILLED: (state, action: PayloadAction<number>) => {
      state.managing = false;
      state.groups.UserGroups = state.groups.UserGroups.filter(g => g.id !== action.payload);
    },
    DELETE_USER_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    ADD_PRODUCT_USERS: (state, _: PayloadAction<AddProductUserRequest>) => {
      state.managing = true;
    },
    ADD_PRODUCT_USERS_FULFILLED: (state, action: PayloadAction<AddProductUserRequest>) => {
      state.managing = false;
      state.active.users = [];
      state.productUsers = sortProductUsers(
        state.productUsers.concat(
          action.payload.userIds.map(id => ({
            id,
            name: state.users.find(u => u.id === id)!.name,
            email: state.users.find(u => u.id === id)!.email,
            type: 'Unknown',
            group: {
              id: action.payload.groupId,
              name: state.groups.ProductGroups.find(g => g.id === action.payload.groupId)!.name,
            },
          })),
        ),
      );
    },
    ADD_PRODUCT_USERS_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_PRODUCT_USER: (state, _: PayloadAction<UpdateProductUserRequest>) => {
      state.managing = true;
    },
    UPDATE_PRODUCT_USER_FULFILLED: (state, action: PayloadAction<UpdateProductUserRequest>) => {
      state.managing = false;
      state.productUsers = state.productUsers.map(user => {
        if (user.id === action.payload.userId) {
          user.group = {
            name: state.groups.ProductGroups.find(group => group.id === action.payload.groupId)!
              .name,
            id: action.payload.groupId,
          };
        }
        return user;
      });
    },
    UPDATE_PRODUCT_USER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    REMOVE_PRODUCT_USER: (state, _: PayloadAction<RemoveProductUserRequest>) => {
      state.managing = true;
    },
    REMOVE_PRODUCT_USER_FULFILLED: (state, action: PayloadAction<RemoveProductUserRequest>) => {
      state.managing = false;
      state.productUsers = state.productUsers.filter(
        user => action.payload.userIds.indexOf(user.id) === -1,
      );
    },
    REMOVE_PRODUCT_USER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_SELECTED_USERS: (state, action: PayloadAction<User[]>) => {
      state.active.users = action.payload;
    },
    ADD_USERS_TO_GROUP: (state, _: PayloadAction<string[]>) => {
      state.managing = true;
    },
    ADD_USERS_TO_GROUP_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.managing = false;
      state.active.users = state.active.users.concat(
        state.users.filter(u => action.payload.indexOf(u.name) > -1),
      );
      state.groups.UserGroups = updateUsersCount(
        state.groups.UserGroups,
        state.group?.id,
        action.payload.length,
      );
      state.selected.active = [];
      state.selected.available = [];
    },
    ADD_USERS_TO_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    REMOVE_USERS_FROM_GROUP: (state, _: PayloadAction<string[]>) => {
      state.managing = true;
    },
    REMOVE_USERS_FROM_GROUP_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.managing = false;
      state.active.users = state.active.users.filter(u => action.payload.indexOf(u.name) === -1);
      state.groups.UserGroups = updateUsersCount(
        state.groups.UserGroups,
        state.group?.id,
        -action.payload.length,
      );
      state.selected.active = [];
      state.selected.available = [];
    },
    REMOVE_USERS_FROM_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    ADD_PERMISSIONS_TO_PRODUCT_GROUP: (state, _: PayloadAction<string[]>) => {
      state.managing = true;
    },
    ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.managing = false;
      state.active.permissions = state.active.permissions.concat(action.payload);
      state.groups.ProductGroups = updatePermissionsCount(
        state.groups.ProductGroups,
        state.group?.id,
        action.payload.length,
      );
      state.selected.active = [];
      state.selected.available = [];
    },
    ADD_PERMISSIONS_TO_USER_GROUP: (state, _: PayloadAction<string[]>) => {
      state.managing = true;
    },
    ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.managing = false;
      state.active.permissions = state.active.permissions.concat(action.payload);
      state.groups.UserGroups = updatePermissionsCount(
        state.groups.UserGroups,
        state.group?.id,
        action.payload.length,
      );
      state.selected.active = [];
      state.selected.available = [];
    },
    ADD_PERMISSIONS_TO_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP: (state, _: PayloadAction<string[]>) => {
      state.managing = true;
    },
    REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.managing = false;
      state.active.permissions = state.active.permissions.filter(
        p => action.payload.indexOf(p) === -1,
      );
      state.groups.ProductGroups = updatePermissionsCount(
        state.groups.ProductGroups,
        state.group?.id,
        -action.payload.length,
      );
      state.selected.active = [];
      state.selected.available = [];
    },
    REMOVE_PERMISSIONS_FROM_USER_GROUP: (state, _: PayloadAction<string[]>) => {
      state.managing = true;
    },
    REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED: (state, action: PayloadAction<string[]>) => {
      state.managing = false;
      state.active.permissions = state.active.permissions.filter(
        p => action.payload.indexOf(p) === -1,
      );
      state.groups.UserGroups = updatePermissionsCount(
        state.groups.UserGroups,
        state.group?.id,
        -action.payload.length,
      );
      state.selected.active = [];
      state.selected.available = [];
    },
    REMOVE_PERMISSIONS_FROM_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    TOGGLE_PERMISSIONS_GROUP_TYPE: state => {
      state.type = state.type === 'User' ? 'Product' : 'User';
    },
    TOGGLE_PERMISSIONS_MODE: state => {
      state.mode = state.mode === 'Add' ? 'Edit' : 'Add';
    },
    SET_AVAILABLE_FILTER: (state, action: PayloadAction<string>) => {
      state.filters.available = action.payload;
    },
    SET_ACTIVE_FILTER: (state, action: PayloadAction<string>) => {
      state.filters.active = action.payload;
    },
    SET_AVAILABLE_SELECTED_OPTIONS: (state, action: PayloadAction<string[]>) => {
      state.selected.available = action.payload;
    },
    SET_ACTIVE_SELECTED_OPTIONS: (state, action: PayloadAction<string[]>) => {
      state.selected.active = action.payload;
    },
  },
  extraReducers: builder => {
    builder.addCase(HIDE_MODAL, state => {
      // [PDSBUIL-2183] This state is shared between admin permissions page and product permissions
      // page. The selected users must be cleared after closing the admin modal or they will
      // unexpectedly show up in the "add users" control in the product permissions page.
      state.active.users = [];
    });
    builder.addCase(SHOW_EDIT_PERMISSION_GROUP_MODAL, (state, action) => {
      state.form = action.payload ? { ...action.payload } : { ...newGroup };
    });
  },
});

export const {
  FETCH_ALL_PERMISSIONS,
  FETCH_ALL_PERMISSIONS_FULFILLED,
  FETCH_ALL_PERMISSIONS_REJECTED,
  FETCH_USER_GROUP,
  FETCH_USER_GROUP_FULFILLED,
  FETCH_USER_GROUP_REJECTED,
  FETCH_PRODUCT_GROUP,
  FETCH_PRODUCT_GROUP_FULFILLED,
  FETCH_PRODUCT_GROUP_REJECTED,
  SET_PERMISSION_GROUP_NAME,
  CREATE_PRODUCT_GROUP,
  CREATE_PRODUCT_GROUP_FULFILLED,
  CREATE_PRODUCT_GROUP_REJECTED,
  CREATE_USER_GROUP,
  CREATE_USER_GROUP_FULFILLED,
  CREATE_USER_GROUP_REJECTED,
  EDIT_PRODUCT_GROUP,
  EDIT_PRODUCT_GROUP_FULFILLED,
  EDIT_PRODUCT_GROUP_REJECTED,
  EDIT_USER_GROUP,
  EDIT_USER_GROUP_FULFILLED,
  EDIT_USER_GROUP_REJECTED,
  DELETE_PRODUCT_GROUP,
  DELETE_PRODUCT_GROUP_FULFILLED,
  DELETE_PRODUCT_GROUP_REJECTED,
  DELETE_USER_GROUP,
  DELETE_USER_GROUP_FULFILLED,
  DELETE_USER_GROUP_REJECTED,
  ADD_PRODUCT_USERS,
  ADD_PRODUCT_USERS_FULFILLED,
  ADD_PRODUCT_USERS_REJECTED,
  UPDATE_PRODUCT_USER,
  UPDATE_PRODUCT_USER_FULFILLED,
  UPDATE_PRODUCT_USER_REJECTED,
  REMOVE_PRODUCT_USER,
  REMOVE_PRODUCT_USER_FULFILLED,
  REMOVE_PRODUCT_USER_REJECTED,
  SET_SELECTED_USERS,
  ADD_USERS_TO_GROUP,
  ADD_USERS_TO_GROUP_FULFILLED,
  ADD_USERS_TO_GROUP_REJECTED,
  REMOVE_USERS_FROM_GROUP,
  REMOVE_USERS_FROM_GROUP_FULFILLED,
  REMOVE_USERS_FROM_GROUP_REJECTED,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP,
  ADD_PERMISSIONS_TO_PRODUCT_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_USER_GROUP,
  ADD_PERMISSIONS_TO_USER_GROUP_FULFILLED,
  ADD_PERMISSIONS_TO_GROUP_REJECTED,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP,
  REMOVE_PERMISSIONS_FROM_PRODUCT_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_USER_GROUP,
  REMOVE_PERMISSIONS_FROM_USER_GROUP_FULFILLED,
  REMOVE_PERMISSIONS_FROM_GROUP_REJECTED,
  TOGGLE_PERMISSIONS_GROUP_TYPE,
  TOGGLE_PERMISSIONS_MODE,
  SET_AVAILABLE_FILTER,
  SET_ACTIVE_FILTER,
  SET_AVAILABLE_SELECTED_OPTIONS,
  SET_ACTIVE_SELECTED_OPTIONS,
} = slice.actions;

export default slice.reducer;
