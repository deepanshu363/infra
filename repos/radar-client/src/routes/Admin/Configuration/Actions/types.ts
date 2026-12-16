import {
  ConfigurationGroup,
  ConfigurationValue,
} from '../../../../redux/slices/configuration/types';

export type WithGroupProps = {
  group: ConfigurationGroup;
};

export type WithValueProps = {
  value: ConfigurationValue;
};
