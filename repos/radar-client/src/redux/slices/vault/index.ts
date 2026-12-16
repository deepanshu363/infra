import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { Credential, VaultState } from './types';
import { SHOW_EDIT_CREDENTIAL_MODAL } from '../modals';

const newCredential: Credential = {
  Access: null,
  Available: false,
  Custom: true,
  Description: '',
  Id: '',
  Optional: true,
  Secret: null,
  Type: null,
  Username: '',
};

export const initialState: VaultState = {
  productId: 0,
  fetching: false,
  managing: false,
  error: '',
  credential: newCredential,
  data: [],
};

export const slice = createSlice({
  name: 'user',
  initialState,
  reducers: {
    FETCH_CREDENTIALS: (state, action: PayloadAction<number>) => {
      state.fetching = true;
      state.error = '';
      if (action.payload !== state.productId) {
        state.data = [];
        state.productId = action.payload;
      }
    },
    FETCH_CREDENTIALS_FULFILLED: (state, action: PayloadAction<Credential[]>) => {
      state.fetching = false;
      state.data = action.payload;
    },
    FETCH_CREDENTIALS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.error = action.payload;
    },
    CREATE_CREDENTIAL: state => {
      state.managing = true;
    },
    CREATE_CREDENTIAL_FULFILLED: (state, action: PayloadAction<Credential>) => {
      state.managing = false;
      if (action.payload.Custom) {
        state.data.push(action.payload);
      } else {
        state.data = state.data.map(credential => {
          if (credential.Id === action.payload.Id) {
            return action.payload;
          } else {
            return credential;
          }
        });
      }
    },
    CREATE_CREDENTIAL_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_CREDENTIAL: state => {
      state.managing = true;
    },
    UPDATE_CREDENTIAL_FULFILLED: (state, action: PayloadAction<Credential>) => {
      state.managing = false;
      state.data = state.data.map(credential => {
        if (credential.Id === action.payload.Id) {
          return action.payload;
        } else {
          return credential;
        }
      });
    },
    UPDATE_CREDENTIAL_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_CREDENTIAL: (state, _: PayloadAction<Credential>) => {
      state.managing = true;
    },
    DELETE_CREDENTIAL_FULFILLED: (state, action: PayloadAction<Credential>) => {
      state.managing = false;
      if (action.payload.Custom) {
        state.data = state.data.filter(credential => credential.Id !== action.payload.Id);
      } else {
        state.data = state.data.map(credential => {
          if (credential.Id === action.payload.Id) {
            return action.payload;
          } else {
            return credential;
          }
        });
      }
    },
    DELETE_CREDENTIAL_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_CREDENTIAL_TYPE: (state, action: PayloadAction<string>) => {
      if (
        action.payload === 'usernamePassword' ||
        action.payload === 'sshUserPrivateKey' ||
        action.payload === 'string'
      ) {
        state.credential.Type = action.payload;
      }
    },
    SET_CREDENTIAL_ID: (state, action: PayloadAction<string>) => {
      state.credential.Id = action.payload;
    },
    SET_CREDENTIAL_DESCRIPTION: (state, action: PayloadAction<string>) => {
      state.credential.Description = action.payload;
    },
    SET_CREDENTIAL_USERNAME: (state, action: PayloadAction<string>) => {
      state.credential.Username = action.payload;
    },
    SET_CREDENTIAL_SECRET: (state, action: PayloadAction<string>) => {
      state.credential.Secret = action.payload;
    },
  },
  extraReducers: builder => {
    builder.addCase(SHOW_EDIT_CREDENTIAL_MODAL, (state, action) => {
      state.credential = action.payload ? { ...action.payload } : { ...newCredential };
    });
  },
});

export const {
  FETCH_CREDENTIALS,
  FETCH_CREDENTIALS_FULFILLED,
  FETCH_CREDENTIALS_REJECTED,
  CREATE_CREDENTIAL,
  CREATE_CREDENTIAL_FULFILLED,
  CREATE_CREDENTIAL_REJECTED,
  UPDATE_CREDENTIAL,
  UPDATE_CREDENTIAL_FULFILLED,
  UPDATE_CREDENTIAL_REJECTED,
  DELETE_CREDENTIAL,
  DELETE_CREDENTIAL_FULFILLED,
  DELETE_CREDENTIAL_REJECTED,
  SET_CREDENTIAL_TYPE,
  SET_CREDENTIAL_ID,
  SET_CREDENTIAL_DESCRIPTION,
  SET_CREDENTIAL_USERNAME,
  SET_CREDENTIAL_SECRET,
} = slice.actions;

export default slice.reducer;
