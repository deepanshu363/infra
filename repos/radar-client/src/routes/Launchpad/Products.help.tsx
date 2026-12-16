export const help = {
  main: (
    <div>
      <p>
        <strong>Create or Edit a Product</strong>
      </p>
      <p>
        To create a new Product select <code>New Product</code> option from the product dropdown and
        fill in the rest of the fields. View the inline help for details on each field.
      </p>
      <p>
        To edit a Product select the name of the product to be updated from the dropdown and fill in
        the rest of the fields.
      </p>
      <p>
        Upon successful creation/update, the new or updated Product will be added to the Products
        tree on the left hand side of this page. If an error occurs, an error message will be
        displayed.
      </p>
    </div>
  ),
  products: (
    <div>
      <p>
        <strong>Product</strong>
      </p>
      <p>
        To create a new product select the <code>New Product</code> option.
      </p>
      <p>To edit an existing product select the name to be updated from the dropdown.</p>
    </div>
  ),
  shortName: (
    <div>
      <p>
        <strong>Short Name</strong>
      </p>
      <p>
        The short name for the Product. This name is used in the Orbit Jenkins path &amp; the Radar
        URL.
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  longName: (
    <div>
      <p>
        <strong>Long Name</strong>
      </p>
      <p>This is the official name for the Product. This name is displayed in Radar.</p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  active: (
    <div>
      <p>
        <strong>Active</strong>
      </p>
      <p>
        Click <code>Yes</code> to make the product active.
      </p>
      <p>
        Click <code>No</code> to make the product inactive (inactive products are not displayed in
        the product tree)
      </p>
    </div>
  ),
};
