using Microsoft.EntityFrameworkCore;
using RadarBackend.Data;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Repositories.impl
{
    public class MembershipRepository(BaseContext context, TimeProvider timeProvider) : IMembershipRepository
    {
        private static readonly string PRODUCT_ADMIN_GROUP_NAME = "PRODUCT ADMIN";
        private static readonly string PRODUCT_WRITE_GROUP_NAME = "PRODUCT WRITE";

        /// <summary>
        /// Save a user
        /// </summary>
        /// <param name="user">The user to be saved</param>
        /// <returns>The saved user</returns>
        public User SaveUser(User user)
        {
            User? existingUser = null;
            try
            {
                existingUser = context.Users.SingleOrDefault(u => u.Active && u.Wwid == user.Wwid && u.Wwid != null);
                if (existingUser == null)
                {
                    existingUser = context.Users.SingleOrDefault(u => u.Active && u.Username.ToLower() == user.Username.ToLower());
                }
                if (existingUser == null)
                {
                    context.Users.Add(user);
                    context.SaveChanges();
                }
                else
                {
                    existingUser.LastLogin = timeProvider.GetUtcNow().UtcDateTime;
                    existingUser.Email = user.Email;
                    existingUser.Wwid = user.Wwid;
                    existingUser.Username = user.Username;
                    existingUser.BuildSystemLogin = user.BuildSystemLogin;
                    existingUser.CostCenter = user.CostCenter;
                    existingUser.BusinessGroup = user.BusinessGroup;
                    existingUser.BusinessUnit = user.BusinessUnit;
                    context.SaveChanges();
                }
            }
            catch (DbUpdateConcurrencyException e)
            {
                // Handle the conflict or forcefully save
                foreach (var entry in e.Entries)
                {
                    var values = entry.GetDatabaseValues();
                    if (values != null)
                    {
                        entry.OriginalValues.SetValues(values);
                    }
                }
                context.SaveChanges();
            }
            if (existingUser != null)
            {
                return existingUser;
            }
            else
            {
                return user;
            }
        }

        /// <summary>
        /// Get a user
        /// </summary>
        /// <param name="username">The username</param>
        /// <returns>A user</returns>
        public User? GetUser(string username)
        {
            return context.Users.SingleOrDefault(u => u.Active && u.Username.ToLower() == username.ToLower());
        }

        /// <summary>
        /// Get a user by ID
        /// </summary>
        /// <param name="id">The User Id</param>
        /// <returns>A user</returns>
        public User? GetUser(int id)
        {
            return context.Users.AsNoTracking().SingleOrDefault(u => u.Id == id);
        }

        /// <summary>
        /// Get a list of product groups
        /// </summary>
        /// <returns>A list of product groups</returns>
        public IEnumerable<FlatProductGroupCount> GetProductGroupCounts()
        {
            return context
                .ProductGroups.AsNoTracking()
                .Include(g => g.ProductGroupPermissions)
                .Select(g => new FlatProductGroupCount { Group = g, Permissions = g.ProductGroupPermissions.Count() })
                .ToList();
        }

        /// <summary>
        /// Get a list of user groups
        /// </summary>
        /// <returns>A list of user groups</returns>
        public IEnumerable<FlatGroupCount> GetGroupCounts()
        {
            return context
                .Groups.AsNoTracking()
                .Select(g => new FlatGroupCount
                {
                    Group = g,
                    Permissions = g.GroupPermissions.Count(),
                    Users = g.GroupUsers.Count(),
                })
                .ToList();
        }

        /// <summary>
        /// Get a user group by id
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>A user group</returns>
        public FlatGroup? GetGroupById(int groupId)
        {
            var group = context
                .Groups.AsNoTracking()
                .Include(g => g.GroupPermissions)
                .Include(g => g.GroupUsers)
                    .ThenInclude(gu => gu.User)
                .SingleOrDefault(g => g.Id == groupId);
            if (group == null)
            {
                return null;
            }
            return new FlatGroup
            {
                Group = group,
                Permissions = group.GroupPermissions.Select(p => p.Permission).ToList(),
                Users = group.GroupUsers.Select(p => p.User).ToList(),
            };
        }

        /// <summary>
        /// Get a user group by name
        /// </summary>
        /// <param name="name">The name of the group</param>
        /// <returns>A user group</returns>
        public FlatGroup? GetGroupByName(string name)
        {
            var group = context
                .Groups.AsNoTracking()
                .Include(g => g.GroupPermissions)
                .Include(g => g.GroupUsers)
                    .ThenInclude(gu => gu.User)
                .SingleOrDefault(g => g.Name.ToLower() == name.ToLower());
            if (group == null)
            {
                return null;
            }
            return new FlatGroup
            {
                Group = group,
                Permissions = group.GroupPermissions.Select(p => p.Permission).ToList(),
                Users = group.GroupUsers.Select(p => p.User).ToList(),
            };
        }

        /// <summary>
        /// Edit a group
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <param name="name">The new group name</param>
        /// <param name="updatedBy">The user id</param>
        /// <returns>void</returns>
        public void EditGroup(int groupId, string name, int updatedBy)
        {
            var group = context.Groups.Single(g => g.Id == groupId);
            group.Name = name;
            group.UpdatedBy = updatedBy;
            group.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Delete a group
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>void</returns>
        public void DeleteGroup(int groupId)
        {
            var group = context.Groups.Single(g => g.Id == groupId);
            context.Groups.Remove(group);
            context.SaveChanges();
        }

        /// <summary>
        /// Get a product group by id
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>A product group</returns>
        public FlatProductGroup? GetProductGroupById(int groupId)
        {
            var group = context.ProductGroups.AsNoTracking().Include(g => g.ProductGroupPermissions).SingleOrDefault(g => g.Id == groupId);
            if (group == null)
            {
                return null;
            }
            return new FlatProductGroup { Group = group, Permissions = group.ProductGroupPermissions.Select(p => p.Permission).ToList() };
        }

        /// <summary>
        /// Get a product group by name
        /// </summary>
        /// <param name="name">The name of the group</param>
        /// <returns>A product group</returns>
        public FlatProductGroup? GetProductGroupByName(string name)
        {
            var group = context
                .ProductGroups.AsNoTracking()
                .Include(g => g.ProductGroupPermissions)
                .SingleOrDefault(pg => pg.Name.ToLower() == name.ToLower());
            if (group == null)
            {
                return null;
            }
            return new FlatProductGroup { Group = group, Permissions = group.ProductGroupPermissions.Select(p => p.Permission).ToList() };
        }

        /// <summary>
        /// Edit a product group
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <param name="name">The new group name</param>
        /// <param name="updatedBy">The user id</param>
        /// <returns>void</returns>
        public void EditProductGroup(int groupId, string name, int updatedBy)
        {
            var group = context.ProductGroups.Single(g => g.Id == groupId);
            group.Name = name;
            group.UpdatedBy = updatedBy;
            group.UpdatedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
        }

        /// <summary>
        /// Delete a group
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>void</returns>
        public void DeleteProductGroup(int groupId)
        {
            var group = context.ProductGroups.Single(g => g.Id == groupId);
            context.ProductGroups.Remove(group);
            context.SaveChanges();
        }

        /// <summary>
        /// Get users
        /// </summary>
        /// <returns>A list of users</returns>
        public IEnumerable<User> GetUsers()
        {
            return context.Users.AsNoTracking().Where(u => !u.IsServiceAccount).OrderBy(u => u.Username).ToList();
        }

        /// <summary>
        /// Get users by ids
        /// </summary>
        /// <param name="userIds">List of user ids</param>
        /// <returns>A list of users</returns>
        public IEnumerable<User> GetLDAPUsersByIds(int[] userIds)
        {
            return context
                .Users.AsNoTracking()
                .Where(u => u.Active && !u.IsServiceAccount && userIds.Contains(u.Id) && (u.Password == null || u.Password == ""))
                .ToList();
        }

        /// <summary>
        /// Add users to group
        /// </summary>
        /// <param name="userIds">The user ids</param>
        /// <param name="groupId">The group id</param>
        /// <param name="grantedBy">The user id</param>
        /// <returns>True if successful, else false</returns>
        public bool AddUsersToGroup(int[] userIds, int groupId, int grantedBy)
        {
            //Create a list of new group users
            var listGroupUsers = new List<GroupUser>();
            foreach (int userId in userIds)
            {
                //Check if user exists
                var user = context.Users.SingleOrDefault(u => u.Id == userId);
                if (user == null)
                {
                    return false;
                }
                //Check if the link already exists
                var gu = context.GroupUsers.SingleOrDefault(o => o.UserId == userId && o.GroupId == groupId);
                if (gu == null)
                {
                    //Add the permission to be created
                    listGroupUsers.Add(
                        new GroupUser
                        {
                            GroupId = groupId,
                            UserId = userId,
                            GrantedBy = grantedBy,
                            GrantedOn = timeProvider.GetUtcNow().UtcDateTime,
                        }
                    );
                }
            }
            //If there are any group users to be created
            if (listGroupUsers.Count > 0)
            {
                context.GroupUsers.AddRange(listGroupUsers);
                context.SaveChanges();
            }
            return true;
        }

        /// <summary>
        /// Remove users from group
        /// </summary>
        /// <param name="userIds">The user ids</param>
        /// <param name="groupId">The group id</param>
        /// <returns>True if successful, else false</returns>
        public bool RemoveUsersFromGroup(int[] userIds, int groupId)
        {
            //Create a list of group users to be deleted
            var listGroupUsers = new List<GroupUser>();
            foreach (int userId in userIds)
            {
                //Check if user exists
                var user = context.Users.SingleOrDefault(u => u.Id == userId);
                if (user == null)
                {
                    return false;
                }
                //Check if the link already exists
                var gu = context.GroupUsers.SingleOrDefault(o => o.UserId == userId && o.GroupId == groupId);
                if (gu != null)
                {
                    listGroupUsers.Add(gu);
                }
            }
            //If there are any group users to be deleted
            if (listGroupUsers.Count > 0)
            {
                context.GroupUsers.RemoveRange(listGroupUsers);
                context.SaveChanges();
            }
            return true;
        }

        /// <summary>
        /// Add permissions to user group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        /// <param name="grantedBy">The user id</param>
        public void AddPermissionsToGroup(string[] permissions, int groupId, int grantedBy)
        {
            //Create a list of new group permissions
            var listGroupPermission = new List<GroupPermission>();
            foreach (string permission in permissions)
            {
                //Check if the link already exists
                var gp = context.GroupPermissions.SingleOrDefault(p => p.Permission == permission && p.GroupId == groupId);
                if (gp == null)
                {
                    //Add the permission to be created
                    listGroupPermission.Add(
                        new GroupPermission
                        {
                            GroupId = groupId,
                            Permission = permission,
                            GrantedBy = grantedBy,
                            GrantedOn = timeProvider.GetUtcNow().UtcDateTime,
                        }
                    );
                }
            }
            //If there are any group permissions to be created
            if (listGroupPermission.Count > 0)
            {
                context.GroupPermissions.AddRange(listGroupPermission);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Remove permissions from user group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        public void RemovePermissionsFromGroup(string[] permissions, int groupId)
        {
            //Create a list of new group permissions
            var listGroupPermission = new List<GroupPermission>();
            foreach (var permission in permissions)
            {
                //Check if the link already exists
                var gp = context.GroupPermissions.SingleOrDefault(p => p.Permission == permission && p.GroupId == groupId);
                if (gp != null)
                {
                    //Add the permission to be created
                    listGroupPermission.Add(gp);
                }
            }
            //If there are any group permissions to be deleted
            if (listGroupPermission.Count > 0)
            {
                context.GroupPermissions.RemoveRange(listGroupPermission);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Get users in a product
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <returns>True if successful, else false</returns>
        public IEnumerable<FlatProductUser> GetUsersInProduct(int productId)
        {
            return context
                .ProductGroupUsers.AsNoTracking()
                .Where(pgu => pgu.ProductId == productId && !pgu.User.IsServiceAccount)
                .Select(pgu => new FlatProductUser { User = pgu.User, Group = pgu.ProductGroup })
                .ToList();
        }

        /// <summary>
        /// Add users to a product
        /// </summary>
        /// <param name="userIds">The user ids</param>
        /// <param name="productId">The product id</param>
        /// <param name="grantedBy">The id of the user who granted access</param>
        /// <returns>bool</returns>
        public bool AddUsersToProduct(int[] userIds, int productId, int grantedBy)
        {
            var productGroupUsers = new List<ProductGroupUser>();

            bool doesGroupHaveAdmin = context
                .ProductGroupUsers.Where(pgu => pgu.ProductId == productId && pgu.ProductGroup.Name == PRODUCT_ADMIN_GROUP_NAME)
                .Any();
            int adminGroupId = context.ProductGroups.Where(pg => pg.Name == PRODUCT_ADMIN_GROUP_NAME).Single().Id;
            int writeGroupId = context.ProductGroups.Where(pg => pg.Name == PRODUCT_WRITE_GROUP_NAME).Single().Id;
            foreach (int userId in userIds)
            {
                //Check if user exists
                var user = context.Users.SingleOrDefault(u => u.Id == userId);
                if (user == null)
                {
                    return false;
                }
                //Check if it exists
                var pgu = context.ProductGroupUsers.SingleOrDefault(p => p.UserId == userId && p.ProductId == productId);
                if (pgu == null)
                {
                    int setGroupId = doesGroupHaveAdmin ? writeGroupId : adminGroupId;
                    doesGroupHaveAdmin = true;
                    //Add to the list
                    productGroupUsers.Add(
                        new ProductGroupUser
                        {
                            UserId = userId,
                            ProductId = productId,
                            ProductGroupId = setGroupId,
                            GrantedBy = grantedBy,
                            GrantedOn = timeProvider.GetUtcNow().UtcDateTime,
                        }
                    );
                }
            }

            if (productGroupUsers.Count > 0)
            {
                context.ProductGroupUsers.AddRange(productGroupUsers);
                context.SaveChanges();
            }
            return true;
        }

        /// <summary>
        /// Remove users from product
        /// </summary>
        /// <param name="userIds">The ids of the users</param>
        /// <param name="productId">The id of the product</param>
        /// <returns>True if successful, else false</returns>
        public bool RemoveUsersFromProduct(int[] userIds, int productId)
        {
            var productGroupUsers = new List<ProductGroupUser>();
            foreach (int userId in userIds)
            {
                var user = context.Users.SingleOrDefault(u => u.Id == userId);
                if (user == null)
                {
                    return false;
                }
                //Check if link exists
                var pgu = context.ProductGroupUsers.SingleOrDefault(p => p.ProductId == productId && p.UserId == userId);
                if (pgu != null)
                    productGroupUsers.Add(pgu);
            }
            if (productGroupUsers.Count > 0)
            {
                context.ProductGroupUsers.RemoveRange(productGroupUsers);
                context.SaveChanges();
            }
            return true;
        }

        /// <summary>
        /// Save a group to the database
        /// </summary>
        /// <param name="group">The new group</param>
        /// <returns>The group with id</returns>
        public int SaveGroup(Group group)
        {
            context.Groups.AddRange(group);
            context.SaveChanges();
            return group.Id;
        }

        /// <summary>
        /// Save a product group to the database
        /// </summary>
        /// <param name="productGroup">The new product group</param>
        /// <returns>The product group with id</returns>
        public int SaveProductGroup(ProductGroup productGroup)
        {
            context.ProductGroups.AddRange(productGroup);
            context.SaveChanges();
            return productGroup.Id;
        }

        /// <summary>
        /// Update a product group user
        /// </summary>
        /// <param name="userId">The user id</param>
        /// <param name="productId">The id of the product</param>
        /// <param name="groupId">The product group id</param>
        /// <param name="grantedBy">The user id</param>
        /// <returns>True if successful, else false</returns>
        public bool UpdateProductGroupUser(int userId, int productId, int groupId, int grantedBy)
        {
            var pgu = context.ProductGroupUsers.SingleOrDefault(p => p.UserId == userId && p.ProductId == productId);
            if (pgu == null)
            {
                return false;
            }
            pgu.ProductGroupId = groupId;
            pgu.GrantedBy = grantedBy;
            pgu.GrantedOn = timeProvider.GetUtcNow().UtcDateTime;
            context.SaveChanges();
            return true;
        }

        /// <summary>
        /// Add permissions to product group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        /// <param name="grantedBy">The user id</param>
        /// <returns>void</returns>
        public void AddPermissionsToProductGroup(string[] permissions, int groupId, int grantedBy)
        {
            //Create a list of new group permissions
            var listGroupPermission = new List<ProductGroupPermission>();
            foreach (string permission in permissions)
            {
                //Check if the link already exists
                var gp = context.ProductGroupPermissions.SingleOrDefault(p => p.Permission == permission && p.ProductGroupId == groupId);
                if (gp == null)
                {
                    //Add the permission to be created
                    listGroupPermission.Add(
                        new ProductGroupPermission
                        {
                            ProductGroupId = groupId,
                            Permission = permission,
                            GrantedBy = grantedBy,
                            GrantedOn = timeProvider.GetUtcNow().UtcDateTime,
                        }
                    );
                }
            }
            //If there are any group permissions to be created
            if (listGroupPermission.Count > 0)
            {
                context.ProductGroupPermissions.AddRange(listGroupPermission);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Remove permissions from product group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemovePermissionsFromProductGroup(string[] permissions, int groupId)
        {
            //Create a list of new group permissions
            var listGroupPermission = new List<ProductGroupPermission>();
            foreach (var permission in permissions)
            {
                //Check if the link already exists
                var gp = context.ProductGroupPermissions.SingleOrDefault(p => p.Permission == permission && p.ProductGroupId == groupId);
                if (gp != null)
                {
                    //Add the permission to be created
                    listGroupPermission.Add(gp);
                }
            }
            //If there are any group permissions to be deleted
            if (listGroupPermission.Count > 0)
            {
                context.ProductGroupPermissions.RemoveRange(listGroupPermission);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Get groups by user
        /// </summary>
        /// <param name="userId">The id of the user</param>
        /// <returns>A list of groups</returns>
        public IEnumerable<GroupUser> GetGroupsByUser(int userId)
        {
            return context
                .GroupUsers.AsNoTracking()
                .Include(gu => gu.User)
                .Include(gu => gu.Group)
                    .ThenInclude(g => g.GroupPermissions)
                .Where(gu => gu.UserId == userId)
                .ToList();
        }

        /// <summary>
        /// Get groups by permission
        /// </summary>
        /// <param name="permission">The permission</param>
        /// <returns>A list of groups</returns>
        public IEnumerable<GroupPermission> GetGroupsByPermission(string permission)
        {
            return context.GroupPermissions.AsNoTracking().Where(gp => gp.Permission == permission).ToList();
        }

        /// <summary>
        /// Get product groups by permission
        /// </summary>
        /// <param name="permission">The permission</param>
        /// <returns>A list of product groups</returns>
        public IEnumerable<ProductGroupPermission> GetProductGroupsByPermission(string permission)
        {
            return context.ProductGroupPermissions.AsNoTracking().Where(gp => gp.Permission == permission).ToList();
        }

        /// <summary>
        /// Get product group user
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <param name="groupId">The product group id</param>
        /// <param name="userId">The user id</param>
        /// <returns>A Product group user</returns>
        public ProductGroupUser? GetProductGroupUserByProductAndGroupAndUser(int productId, int groupId, int userId)
        {
            return context
                .ProductGroupUsers.AsNoTracking()
                .SingleOrDefault(pgu => pgu.ProductId == productId && pgu.UserId == userId && pgu.ProductGroupId == groupId);
        }

        /// <summary>
        /// Remove all permissions from user group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllPermissionsFromGroup(int groupId)
        {
            //Create a list of all group permissions
            var listGroupPermission = context.GroupPermissions.Where(p => p.GroupId == groupId);
            //If there are any group permissions to be deleted
            if (listGroupPermission.Any())
            {
                context.GroupPermissions.RemoveRange(listGroupPermission);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Remove all users from user group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllUsersFromGroup(int groupId)
        {
            //Create a list of all group users
            var listGroupUsers = context.GroupUsers.Where(p => p.GroupId == groupId);
            //If there are any group users to be deleted
            if (listGroupUsers.Any())
            {
                context.GroupUsers.RemoveRange(listGroupUsers);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Remove all permissions from product group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllPermissionsFromProductGroup(int groupId)
        {
            //Create a list of all product group permissions
            var listGroupPermission = context.ProductGroupPermissions.Where(p => p.ProductGroupId == groupId);
            //If there are any product group permissions to be deleted
            if (listGroupPermission.Any())
            {
                context.ProductGroupPermissions.RemoveRange(listGroupPermission);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Remove all users from product group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllUsersFromProductGroup(int groupId)
        {
            //Create a list of all product group users
            var listGroupUsers = context.ProductGroupUsers.Where(p => p.ProductGroupId == groupId);
            //If there are any product group users to be deleted
            if (listGroupUsers.Any())
            {
                context.ProductGroupUsers.RemoveRange(listGroupUsers);
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Get product groups by user id
        /// </summary>
        /// <param name="userId">The user id</param>
        /// <returns>A list of product groups</returns>
        public IEnumerable<ProductGroup> GetProductGroupsByUserId(int userId)
        {
            return context
                .ProductGroupUsers.AsNoTracking()
                .Include(pgu => pgu.ProductGroup)
                    .ThenInclude(pg => pg.ProductGroupPermissions)
                .Include(pgu => pgu.ProductGroup)
                    .ThenInclude(pg => pg.ProductGroupUsers)
                .Where(pgu => pgu.UserId == userId)
                .Select(pg => pg.ProductGroup)
                .Distinct()
                .ToList();
        }

        /// <summary>
        /// Get product group id by name
        /// </summary>
        /// <param name="productGroupName">The product group name</param>
        /// <returns>The Id of the product group name</returns>
        public int GetProductGroupIdByName(string productGroupName)
        {
            return context.ProductGroups.AsNoTracking().Single(pg => pg.Name == productGroupName).Id;
        }

        /// <summary>
        /// Get a user by WWID
        /// </summary>
        /// <param name="wwid">The WWID of the User</param>
        /// <returns>A user</returns>
        public User? GetUserByWWID(string wwid)
        {
            return context.Users.SingleOrDefault(u => u.Active && u.Wwid == wwid);
        }

        /// <summary>
        /// Get a user by Build System Login
        /// </summary>
        /// <param name="buildSystemLogin">The Build System login of the User</param>
        /// <returns>A user</returns>
        public User? GetUserByBuildSystemLogin(string buildSystemLogin)
        {
            return context.Users.AsNoTracking().SingleOrDefault(u => u.BuildSystemLogin == buildSystemLogin);
        }

        /// <summary>
        /// Update the last login time for a user
        /// </summary>
        /// <param name="username">The username for which to update the last login</param>
        public void UpdateLastLogin(string username)
        {
            var user = context.Users.SingleOrDefault(u => u.Username == username);
            if (user != null)
            {
                user.LastLogin = timeProvider.GetUtcNow().UtcDateTime;
                context.SaveChanges();
            }
        }

        /// <summary>
        /// Sets the service account for a product
        /// </summary>
        /// <param name="productID">The id of the product to set the service account for</param>
        /// <param name="serviceAccountId">The id of the service account user to assign to the product</param>
        public void SetServiceAccount(int productID, int serviceAccountId)
        {
            var product = context.Products.Single(p => p.ProductId == productID);
            product.ServiceAccountId = serviceAccountId;
            context.SaveChanges();
        }

        /// <summary>
        /// Check whether removing a user from a product will remove the last admin.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <param name="userIds">The user ids</param>
        /// <returns>True if another admin will exist</returns>
        public bool AdminWillExistAfterRemoval(int productId, IEnumerable<int> userIds)
        {
            return context.ProductGroupUsers.Any(pgu =>
                pgu.ProductGroup.Name == PRODUCT_ADMIN_GROUP_NAME && pgu.ProductId == productId && !userIds.Contains(pgu.UserId)
            );
        }

        /// <summary>
        /// Check whether updating a user from a product will remove the last admin.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <param name="userId">The user ids</param>
        /// <returns>True if another admin will exist</returns>
        public bool AdminWillExistAfterUpdate(int productId, int userId)
        {
            return context.ProductGroupUsers.Any(pgu =>
                pgu.ProductGroup.Name == PRODUCT_ADMIN_GROUP_NAME && pgu.ProductId == productId && userId != pgu.UserId
            );
        }
    }
}
