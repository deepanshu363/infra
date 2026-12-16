import { VM_SIZES } from '../servers/constants';

export type VmSize = (typeof VM_SIZES)[number];

export type Version = {
  Active: boolean;
  ComponentID: number;
  ComponentConfigId: number;
  ComponentLongName: string;
  ComponentName: string;
  ComponentVersion: string;
  NextBuildNumber: number;
  ProductID: number;
};

export type Component = {
  Id: number;
  LongName: string;
  ShortName: string;
  WhitelistingPromotionState: number | null;
  Active: boolean;
  WhitelistingExclusions: string[];
};

export type Product = {
  Active: boolean;
  CanKeepNodeOnFailure: boolean;
  ComponentConfigs: Component[];
  Components: Version[];
  GUID: string;
  MaxVMSize: VmSize;
  ProductID: number;
  ProductLongName: string;
  ProductShortName: string;
  ServerStatus: string;
};

export type ProductForm = {
  id: string;
  shortName: string;
  longName: string;
  active: boolean;
  user_warned: boolean;
};

export type ComponentForm = {
  productId: number;
  id: string;
  shortName: string;
  longName: string;
  whitelistingMilestone: number;
  whitelistingPromotionState: number | null;
  active: boolean;
  whitelistingExclusions: string[];
};

export type VersionForm = {
  id: string;
  active: boolean;
  nextBuildNumber?: number;
};

export type LaunchpadState = {
  fetchingProducts: boolean;
  products: Product[];
  allProducts: Product[];
  components: Component[];
  versions: Version[];
  error: string;
  product: ProductForm;
  component: ComponentForm;
  version: VersionForm;
  managing: boolean;
  updatingProductId?: number;
  fetchingMilestones: boolean;
  milestones: Milestone[];
};

export type Milestone = {
  BuildMileStoneId: number;
  BuildMilestoneName: string;
  BuildMileStoneLevel: number;
  PromotionState: number;
  Active: number;
};
