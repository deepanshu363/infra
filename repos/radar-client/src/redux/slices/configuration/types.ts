export type ConfigurationType = 'Value' | 'Group';

export type ConfigurationValue = {
  Key: string;
  NewKey?: string;
  Value: string;
  Description: string;
  Groups: string[];
};

export type ConfigurationGroup = {
  Name: string;
  NewName?: string;
  Description: string;
};

export type UpdateGroupRequest = {
  CloseModal: boolean;
  Key: string;
  Group: string;
};

export type ConfigurationState = {
  value: ConfigurationValue;
  values: ConfigurationValue[];
  fetchingValues: boolean;
  fetchingValuesError: boolean;
  fetchingValuesErrorResponse: string;
  group: ConfigurationGroup;
  groups: ConfigurationGroup[];
  fetchingGroups: boolean;
  fetchingGroupsError: boolean;
  fetchingGroupsErrorResponse: string;
  managing: boolean;
  type: ConfigurationType;
};
