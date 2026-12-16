import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { FetchUsernameResponse, LoginResponse, UserPermissions, UserState } from './types';

export const initialState: UserState = {
  username: '',
  fetchingUsername: false,
  fetchingUserPermissions: false,
  userPermissions: {
    isRoot: false,
    global: [],
    productGroups: [],
  },
  signInForm: {
    initialised: false,
    username: '',
    password: '',
    managing: false,
    returnUrl: '',
  },
};

export const slice = createSlice({
  name: 'user',
  initialState,
  reducers: {
    FETCH_USERNAME: state => {
      state.fetchingUsername = true;
    },
    FETCH_USERNAME_FULFILLED: (state, action: PayloadAction<FetchUsernameResponse>) => {
      state.fetchingUsername = false;
      state.username = action.payload.Username;
      state.signInForm.initialised = true;
    },
    FETCH_USERNAME_REJECTED: (state, _: PayloadAction<string>) => {
      state.fetchingUsername = false;
    },
    FETCH_USER_PERMISSIONS: state => {
      state.fetchingUserPermissions = true;
    },
    FETCH_USER_PERMISSIONS_FULFILLED: (state, action: PayloadAction<UserPermissions>) => {
      state.fetchingUserPermissions = false;
      state.userPermissions = action.payload;
    },
    FETCH_USER_PERMISSIONS_REJECTED: (state, _: PayloadAction<string>) => {
      state.fetchingUserPermissions = false;
    },
    SET_SIGNIN_USERNAME: (state, action: PayloadAction<string>) => {
      state.signInForm.username = action.payload;
    },
    SET_SIGNIN_PASSWORD: (state, action: PayloadAction<string>) => {
      state.signInForm.password = action.payload;
    },
    DISABLE_LOGIN: state => {
      state.signInForm.managing = true;
    },
    LOGIN: (state, action: PayloadAction<string>) => {
      state.signInForm.managing = true;
      state.signInForm.returnUrl = action.payload;
    },
    LOGIN_FULFILLED: (state, _: PayloadAction<LoginResponse>) => {
      state.signInForm.managing = false;
      state.signInForm.username = '';
      state.signInForm.password = '';
    },
    LOGIN_REJECTED: (state, _: PayloadAction<string>) => {
      state.signInForm.managing = false;
    },
    DROP_ALL_PRIVILEGES: state => {
      state.userPermissions = {
        global: [],
        productGroups: [],
        isRoot: false,
      };
    },
    GAIN_ALL_PRIVILEGES: state => {
      state.userPermissions = {
        global: [],
        productGroups: [],
        isRoot: true,
      };
    },
  },
});

export const {
  FETCH_USERNAME,
  FETCH_USERNAME_FULFILLED,
  FETCH_USERNAME_REJECTED,
  FETCH_USER_PERMISSIONS,
  FETCH_USER_PERMISSIONS_FULFILLED,
  FETCH_USER_PERMISSIONS_REJECTED,
  SET_SIGNIN_USERNAME,
  SET_SIGNIN_PASSWORD,
  DISABLE_LOGIN,
  LOGIN,
  LOGIN_FULFILLED,
  LOGIN_REJECTED,
  DROP_ALL_PRIVILEGES,
  GAIN_ALL_PRIVILEGES,
} = slice.actions;

export default slice.reducer;
