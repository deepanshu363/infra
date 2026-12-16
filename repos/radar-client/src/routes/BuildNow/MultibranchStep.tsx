import { ReactNode } from 'react';
import { SET_BUILD_NOW_STEP } from '../../redux/slices/buildNow';
import { Step } from '../Common/Wizard/Step';
import { useAppSelector } from '../../hooks/useSelector';

type MultibranchStepProps = {
  n: number;
  children: ReactNode;
};

/**
 * Regular pipelines don't have a branch selection step in the build now wizard.
 *
 * @param props The component props
 * @param props.n The step number
 * @param props.children The components to display inside the step
 */
export const MultibranchStep = ({ n, children }: MultibranchStepProps) => {
  const multibranch = useAppSelector(state => state.buildNow.multibranch);
  if (!multibranch) {
    n--;
  }
  return (
    <Step n={n} action={SET_BUILD_NOW_STEP} padding={0}>
      {children}
    </Step>
  );
};
