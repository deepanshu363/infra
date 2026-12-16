import { CSSProperties, ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { useFormContext } from './hooks/useFormContext';
import { WithDisabled } from './WithDisabled';

type ProxyFormProps = {
  children: ReactNode;
  disabled?: (state: RootState) => boolean;
  style?: CSSProperties;
};

export const ProxyForm = ({ children, disabled, style }: ProxyFormProps) => {
  const { setForm, onSubmit } = useFormContext();
  return (
    <form
      style={style}
      onSubmit={onSubmit}
      ref={ref => {
        if (ref) {
          setForm(ref);
        }
      }}
    >
      <WithDisabled selector={disabled ?? (() => false)}>{children}</WithDisabled>
    </form>
  );
};
