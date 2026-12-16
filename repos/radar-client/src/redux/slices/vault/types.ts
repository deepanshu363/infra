export type Credential = {
  Access: string | null;
  Available: boolean;
  Custom: boolean;
  Description: string;
  Id: string;
  Optional: boolean;
  Secret: string | null;
  Type: 'usernamePassword' | 'sshUserPrivateKey' | 'string' | null;
  Username: string | null;
};

export type VaultState = {
  productId: number;
  fetching: boolean;
  managing: boolean;
  credential: Credential;
  data: Credential[];
  error: string;
};
