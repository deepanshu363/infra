export type ProductGroup = {
  name: string;
  permissions: string[];
  productIds: number[];
};

export type UserPermissions = {
  isRoot: boolean;
  global: string[];
  productGroups: ProductGroup[];
};

export type UserState = {
  username: string;
  fetchingUsername: boolean;
  fetchingUserPermissions: boolean;
  userPermissions: UserPermissions;
  signInForm: {
    username: string;
    password: string;
    managing: boolean;
    returnUrl: string;
    initialised: boolean;
  };
};

export type FetchUsernameResponse = {
  Username: string;
};

export type LoginResponse = {
  Token: string;
  ExpiryDate: string;
};
