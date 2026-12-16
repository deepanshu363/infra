import { createAction, createSlice, PayloadAction } from '@reduxjs/toolkit';
import {
  ProductsState,
  MaxVmSizeUpdateRequest,
  CanKeepNodeUpdateRequest,
  ActiveFlagRequest,
} from './types';

export const initialState: ProductsState = {
  // The id of the product that we are managing the vm size for
  managingVmSize: 0,
  // The id of the product that we are managing the "can keep node" flag for
  managingCanKeep: 0,
  // The id of the product that we are managing the "active" flag for
  managingActiveFlag: 0,
};

export const slice = createSlice({
  name: 'launchpad',
  initialState,
  reducers: {
    UPDATE_ACTIVE_FLAG_PENDING: (state, action: PayloadAction<ActiveFlagRequest>) => {
      state.managingActiveFlag = action.payload.ProductID;
    },
    UPDATE_ACTIVE_FLAG_FULFILLED: (state, _: PayloadAction<ActiveFlagRequest>) => {
      state.managingActiveFlag = 0;
    },
    UPDATE_ACTIVE_FLAG_REJECTED: (state, _: PayloadAction<string>) => {
      state.managingActiveFlag = 0;
    },
    UPDATE_CAN_KEEP_PENDING: (state, action: PayloadAction<CanKeepNodeUpdateRequest>) => {
      state.managingCanKeep = action.payload.ProductID;
    },
    UPDATE_CAN_KEEP_FULFILLED: (state, _: PayloadAction<CanKeepNodeUpdateRequest>) => {
      state.managingCanKeep = 0;
    },
    UPDATE_CAN_KEEP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managingCanKeep = 0;
    },
    UPDATE_VM_SIZE_PENDING: (state, action: PayloadAction<MaxVmSizeUpdateRequest>) => {
      state.managingVmSize = action.payload.ProductID;
    },
    UPDATE_VM_SIZE_FULFILLED: (state, _: PayloadAction<MaxVmSizeUpdateRequest>) => {
      state.managingVmSize = 0;
    },
    UPDATE_VM_SIZE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managingVmSize = 0;
    },
  },
});

export const UPDATE_ACTIVE_FLAG = createAction<ActiveFlagRequest>('products/UPDATE_ACTIVE_FLAG');
export const UPDATE_CAN_KEEP = createAction<CanKeepNodeUpdateRequest>('products/UPDATE_CAN_KEEP');
export const UPDATE_VM_SIZE = createAction<MaxVmSizeUpdateRequest>('products/UPDATE_VM_SIZE');

export const {
  UPDATE_ACTIVE_FLAG_FULFILLED,
  UPDATE_ACTIVE_FLAG_PENDING,
  UPDATE_ACTIVE_FLAG_REJECTED,
  UPDATE_CAN_KEEP_FULFILLED,
  UPDATE_CAN_KEEP_PENDING,
  UPDATE_CAN_KEEP_REJECTED,
  UPDATE_VM_SIZE_FULFILLED,
  UPDATE_VM_SIZE_PENDING,
  UPDATE_VM_SIZE_REJECTED,
} = slice.actions;

export default slice.reducer;
