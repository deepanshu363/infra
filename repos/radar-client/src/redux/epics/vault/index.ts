import { createCredentialEpic } from './createCredentialEpic';
import { deleteCredentialEpic } from './deleteCredentialEpic';
import { fetchCredentialsEpic } from './fetchCredentialsEpic';
import { toastEpics } from './toastEpics';
import { updateCredentialEpic } from './updateCredentialEpic';

export const vaultEpics = [
  createCredentialEpic,
  deleteCredentialEpic,
  fetchCredentialsEpic,
  updateCredentialEpic,
  ...toastEpics,
];
