import { Backdrop } from './Backdrop';
import { Body } from './Body';
import { Dismiss } from './Dismiss';
import { Footer } from './Footer/Footer';
import { FormEventHandler } from 'react';
import { Header } from './Header/Header';
import { ReactNode } from 'react';
import { RootState } from '../../../redux/store';
import { WithFormContext } from '../Form/WithFormContext';

type ModalProps = {
  children: ReactNode;
  disabled?: (state: RootState) => boolean;
  margin?: number;
  onSubmit?: FormEventHandler<HTMLFormElement>;
  submit?: ReactNode;
  title: ReactNode;
  width?: number;
};

/**
 * A generic modal dialog
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 * @param props.disabled As redux selector that prevents the dialog
 *                       from closing when it returns a truthy value
 * @param props.margin The amount of margin around the content of the dialog body.
 *                     Defaults to `15` pixels
 * @param props.onSubmit The optional submit form handler
 * @param props.submit Option submit button
 * @param props.title The title to display in the header of the dialog
 * @param props.width The preferred width for the dialog window
 */
export const Modal = ({
  children,
  disabled = () => false,
  margin = 15,
  onSubmit = () => null,
  submit,
  title,
  width = 640,
}: ModalProps) => {
  return (
    <Backdrop disabled={disabled}>
      <Body width={width}>
        <WithFormContext onSubmit={onSubmit}>
          <Header disabled={disabled} title={title} />
          <div style={{ flex: '1 1', overflow: 'auto', padding: 0 }}>
            <div style={{ margin }} role="dialog">
              {children}
            </div>
          </div>
          <Footer disabled={disabled} submit={submit} />
        </WithFormContext>
      </Body>
      <Dismiss disabled={disabled} />
    </Backdrop>
  );
};
