import { AnyAction } from 'redux';
import { Dispatch, SetStateAction } from 'react';
import { RootState } from '../../../../redux/store';

export type ReloadValues = {
  name: string;
  action: AnyAction;
  fetching: (state: RootState) => boolean;
};

export type ReloadContextValues = {
  values?: ReloadValues;
  setValues: Dispatch<SetStateAction<ReloadValues | undefined>>;
};
