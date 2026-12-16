import { Close } from './Close';
import { ReactNode } from 'react';
import { RootState } from '../../../../redux/store';
import { Title } from './Title';
import { WithDisabled } from '../../Form/WithDisabled';

type HeaderProps = {
  disabled: (state: RootState) => boolean;
  title: ReactNode;
};

export const Header = ({ disabled, title }: HeaderProps) => (
  <WithDisabled
    selector={disabled}
    className="text-white bg-dark border-bottom border-gray"
    style={{
      display: 'flex',
      padding: 15,
      justifyContent: 'space-between',
    }}
  >
    <Title>{title}</Title>
    <Close />
  </WithDisabled>
);
