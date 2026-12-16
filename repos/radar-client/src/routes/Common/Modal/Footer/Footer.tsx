import { Close } from './Close';
import { ReactNode } from 'react';
import { RootState } from '../../../../redux/store';
import { WithDisabled } from '../../Form/WithDisabled';

type FooterProps = {
  disabled: (state: RootState) => boolean;
  submit?: ReactNode;
};

export const Footer = ({ disabled, submit }: FooterProps) => (
  <div className="border-top border-gray" style={{ padding: 15, textAlign: 'right' }}>
    <WithDisabled selector={disabled}>
      {submit}
      <Close submit={Boolean(submit)} />
    </WithDisabled>
  </div>
);
