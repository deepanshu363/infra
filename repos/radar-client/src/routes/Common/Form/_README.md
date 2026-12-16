# Form components

The components in this folder are meant to be used to create very simple redux-driven forms.

At the time of writing the "Product Server provisioning" form, as well as 4 launchpad forms use these components. Check those for examples.

The idea is to keep all state in redux and then use these components to render the state in the UI.

Most components will require:

1. A name to use as a label
1. A selector to get its state from redux
1. An action to dispatch for updating its state
1. A help message to display when the component's label is hovered

# Context

The form itself will require a context. This allows to display the submit control outside the form, for example, in the footer of a modal dialog while the form itself is in the body of the modal.

```tsx
<WithFormContext onSubmit={e => doSomething()}>
  <ProxyForm>
    <TextControl {...}>
    <SelectControl {...}>
  </ProxyForm>
  // Can submit from outside the form
  <SubmitControl {...} />
</WithFormContext>
```
