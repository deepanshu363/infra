import { PasswordControl } from '../../Common/Form/PasswordControl';
import { ProxyForm } from '../../Common/Form/ProxyForm';
import { SET_SIGNIN_PASSWORD, SET_SIGNIN_USERNAME, LOGIN } from '../../../redux/slices/user';
import { Submit } from './Submit';
import { TextControl } from '../../Common/Form/TextControl';
import { useDispatch } from 'react-redux';
import { WithFormContext } from '../../Common/Form/WithFormContext';
import { WithReturnUrlProps } from '../types';

export const Form = ({ returnUrl }: WithReturnUrlProps) => {
  const dispatch = useDispatch();
  return (
    <WithFormContext
      onSubmit={e => {
        e.preventDefault();
        dispatch(LOGIN(returnUrl));
      }}
    >
      <ProxyForm disabled={state => state.user.signInForm.managing}>
        <TextControl
          autoFocus
          name="Username"
          help={
            <div>
              <p>Your EntSec username to look up in the LDAP server.</p>
              <p>For OKTA accounts, please use the single sign on button below the form.</p>
              <em>Required field.</em>
            </div>
          }
          selector={state => state.user.signInForm.username}
          set={SET_SIGNIN_USERNAME}
          maxLength={50}
          required
        />
        <PasswordControl
          name="Password"
          help={
            <div>
              <p>Your password.</p>
              <em>Required field.</em>
            </div>
          }
          selector={state => state.user.signInForm.password}
          set={SET_SIGNIN_PASSWORD}
        />
        <Submit />
      </ProxyForm>
    </WithFormContext>
  );
};
