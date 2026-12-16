import { VmSize } from '../launchpad/types';

export type ProductsState = {
  managingVmSize: number;
  managingCanKeep: number;
  managingActiveFlag: number;
};

export type MaxVmSizeUpdateRequest = {
  ProductID: number;
  MaxVMSize: VmSize;
};

export type CanKeepNodeUpdateRequest = {
  ProductID: number;
  CanKeepNodeOnFailure: boolean;
};

export type ActiveFlagRequest = {
  ProductID: number;
  Active: boolean;
};
