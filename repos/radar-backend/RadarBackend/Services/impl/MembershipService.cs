using RadarBackend.Configuration;
using RadarBackend.Exceptions.impl;
using RadarBackend.Models.Entities;
using RadarBackend.Models.Output.Membership;
using RadarBackend.Repositories;

namespace RadarBackend.Services.impl
{
    public class MembershipService(
        IAuthenticationConfiguration configuration,
        IMembershipRepository membershipRepository,
        TimeProvider timeProvider
    ) : IMembershipService
    {
        /// <summary>
        /// Get a user
        /// </summary>
        /// <param name="username">The username</param>
        /// <returns>A user</returns>
        public User? GetUser(string username)
        {
            return membershipRepository.GetUser(username);
        }

        /// <summary>
        /// This method ensures that a user exists in the database with the provided details.
        /// If the user does not exists - it will be created, but only if signup is enabled.
        /// If the user exists - the details will be updated.
        /// Returns the user entity.
        /// </summary>
        /// <param name="username">The user name</param>
        /// <param name="email">The user email</param>
        /// <param name="wwid">The user wwid</param>
        /// <param name="costCenter">The cost center the user belongs to</param>
        /// <param name="businessGroup">The business group the user belongs to</param>
        /// <param name="businessUnit">The business unit  the user belongs to</param>
        /// <returns>The user entity object</returns>
        public User EnsureUser(string username, string email, string wwid, string costCenter, string businessGroup, string businessUnit)
        {
            User? user = null;
            // Default usernames for service accounts
            if (string.IsNullOrEmpty(username))
            {
                username = email.Split('@')[0];
            }
            // Service accounts do not have an employee number
            // If we found an employee number we can match the user using their WWID
            if (!string.IsNullOrEmpty(wwid))
            {
                user = membershipRepository.GetUserByWWID(wwid);
            }
            // If user is not found by WWID, try by username
            if (user == null)
            {
                user = membershipRepository.GetUser(username);
            }
            var nowDt = timeProvider.GetUtcNow().UtcDateTime;

            if (user == null && !configuration.IsSignupEnabled)
            {
                // The user was not found and signup is disabled
                throw new ForbiddenException("User signup is disabled, contact the system administrator.");
            }
            else if (user == null)
            {
                user = new User
                {
                    Username = username,
                    CreatedOn = nowDt,
                    UpdatedOn = nowDt,
                    LastLogin = nowDt,
                    Email = email,
                    Wwid = wwid,
                    BuildSystemLogin = string.IsNullOrEmpty(email) ? username.ToLower() : email.ToLower(),
                    CostCenter = costCenter,
                    BusinessGroup = businessGroup,
                    BusinessUnit = businessUnit,
                    Active = true,
                };
            }
            else if (!user.IsServiceAccount)
            {
                // Update the user email
                if (user.Email != email && !string.IsNullOrEmpty(email))
                {
                    user.Email = email;
                    user.BuildSystemLogin = email.ToLower();
                    user.UpdatedOn = nowDt;
                }
                // Update the username
                if (user.Username != username)
                {
                    user.Username = username;
                    user.UpdatedOn = nowDt;
                    if (string.IsNullOrEmpty(user.Email))
                    {
                        user.BuildSystemLogin = user.Username.ToLower();
                    }
                }
                // Set the WWID if it is not already set
                if (string.IsNullOrEmpty(user.Wwid) && !string.IsNullOrEmpty(wwid))
                {
                    user.Wwid = wwid;
                    user.UpdatedOn = nowDt;
                }
                if (user.CostCenter != costCenter)
                {
                    user.CostCenter = costCenter;
                    user.UpdatedOn = nowDt;
                }
                if (user.BusinessGroup != businessGroup)
                {
                    user.BusinessGroup = businessGroup;
                    user.UpdatedOn = nowDt;
                }
                if (user.BusinessUnit != businessUnit)
                {
                    user.BusinessUnit = businessUnit;
                    user.UpdatedOn = nowDt;
                }
            }
            user.LastLogin = nowDt;
            return membershipRepository.SaveUser(user);
        }

        /// <summary>
        /// Get a list of user groups
        /// </summary>
        /// <returns>A list of user groups</returns>
        public GroupCountsDto GetGroups() =>
            new GroupCountsDto
            {
                UserGroups = membershipRepository.GetGroupCounts().Select(GroupCountDto.Create),
                ProductGroups = membershipRepository.GetProductGroupCounts().Select(ProductGroupCountDto.Create),
            };

        /// <summary>
        /// Get a user group by id
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>A user group</returns>
        public GroupDto? GetGroupById(int groupId)
        {
            var group = membershipRepository.GetGroupById(groupId);
            if (group == null)
            {
                return null;
            }
            return GroupDto.Create(group);
        }

        /// <summary>
        /// Get a user group by name
        /// </summary>
        /// <param name="name">The name of the group</param>
        /// <returns>A user group</returns>
        public GroupDto? GetGroupByName(string name)
        {
            var group = membershipRepository.GetGroupByName(name);
            if (group == null)
            {
                return null;
            }
            return GroupDto.Create(group);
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
            membershipRepository.EditGroup(groupId, name, updatedBy);
        }

        /// <summary>
        /// Delete a group
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>void</returns>
        public void DeleteGroup(int groupId)
        {
            membershipRepository.DeleteGroup(groupId);
        }

        /// <summary>
        /// Get a product group by id
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>A product group</returns>
        public ProductGroupDto? GetProductGroupById(int groupId)
        {
            var group = membershipRepository.GetProductGroupById(groupId);
            if (group == null)
            {
                return null;
            }
            return ProductGroupDto.Create(group);
        }

        /// <summary>
        /// Get a product group by name
        /// </summary>
        /// <param name="name">The name of the group</param>
        /// <returns>A product group</returns>
        public ProductGroupDto? GetProductGroupByName(string name)
        {
            var group = membershipRepository.GetProductGroupByName(name);
            if (group == null)
            {
                return null;
            }
            return ProductGroupDto.Create(group);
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
            membershipRepository.EditProductGroup(groupId, name, updatedBy);
        }

        /// <summary>
        /// Delete a group
        /// </summary>
        /// <param name="groupId">The id of the group</param>
        /// <returns>void</returns>
        public void DeleteProductGroup(int groupId)
        {
            membershipRepository.DeleteProductGroup(groupId);
        }

        /// <summary>
        /// Get users
        /// </summary>
        /// <returns>A list of users</returns>
        public IEnumerable<UserDto> GetUsers()
        {
            return membershipRepository.GetUsers().Select(UserDto.Create);
        }

        /// <summary>
        /// Get LDAP users by id
        /// </summary>
        /// <param name="userIds">List of user ids</param>
        /// <returns>A list of users</returns>
        public IEnumerable<User> GetLdapUsers(int[] userIds)
        {
            return membershipRepository.GetLDAPUsersByIds(userIds);
        }

        /// <summary>
        /// Add users to group
        /// </summary>
        /// <param name="userIds">The user ids</param>
        /// <param name="groupId">The group id</param>
        /// <param name="grantedBy">The user id</param>
        /// <returns>bool</returns>
        public bool AddUsersToGroup(int[] userIds, int groupId, int grantedBy)
        {
            return membershipRepository.AddUsersToGroup(userIds, groupId, grantedBy);
        }

        /// <summary>
        /// Remove users from group
        /// </summary>
        /// <param name="userIds">The user ids</param>
        /// <param name="groupId">The group id</param>
        /// <returns>True if successful, else false</returns>
        public bool RemoveUsersFromGroup(int[] userIds, int groupId)
        {
            return membershipRepository.RemoveUsersFromGroup(userIds, groupId);
        }

        /// <summary>
        /// Add permissions to user group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        /// <param name="grantedBy">The user id</param>
        /// <returns>void</returns>
        public void AddPermissionsToGroup(string[] permissions, int groupId, int grantedBy)
        {
            membershipRepository.AddPermissionsToGroup(permissions, groupId, grantedBy);
        }

        /// <summary>
        /// Remove permissions from user group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemovePermissionsFromGroup(string[] permissions, int groupId)
        {
            membershipRepository.RemovePermissionsFromGroup(permissions, groupId);
        }

        /// <summary>
        /// Get users in a product
        /// </summary>
        /// <param name="productId">The id of the product</param>
        /// <returns>True if successful, else false</returns>
        public IEnumerable<ProductUserDto> GetUsersInProduct(int productId)
        {
            return membershipRepository.GetUsersInProduct(productId).Select(g => ProductUserDto.Create(g));
        }

        /// <summary>
        /// Add users to a product
        /// </summary>
        /// <param name="userIds">The user ids</param>
        /// <param name="productId">The product id</param>
        /// <param name="grantedBy">The id of the user who granted access</param>
        /// <returns>True if successful, else false</returns>
        public bool AddUsersToProduct(int[] userIds, int productId, int grantedBy)
        {
            return membershipRepository.AddUsersToProduct(userIds, productId, grantedBy);
        }

        /// <summary>
        /// Remove users from product
        /// </summary>
        /// <param name="userIds">The ids of the users</param>
        /// <param name="productId">The id of the product</param>
        /// <returns>True if successful, else false</returns>
        public bool RemoveUsersFromProduct(int[] userIds, int productId)
        {
            return membershipRepository.RemoveUsersFromProduct(userIds, productId);
        }

        /// <summary>
        /// Save a group to the database
        /// </summary>
        /// <param name="group">The new group</param>
        /// <returns>The group with id</returns>
        public int SaveGroup(Group group)
        {
            return membershipRepository.SaveGroup(group);
        }

        /// <summary>
        /// Save a product group to the database
        /// </summary>
        /// <param name="productGroup">The new product group</param>
        /// <returns>The product group with id</returns>
        public int SaveProductGroup(ProductGroup productGroup)
        {
            return membershipRepository.SaveProductGroup(productGroup);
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
            return membershipRepository.UpdateProductGroupUser(userId, productId, groupId, grantedBy);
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
            membershipRepository.AddPermissionsToProductGroup(permissions, groupId, grantedBy);
        }

        /// <summary>
        /// Remove permissions from product group
        /// </summary>
        /// <param name="permissions">The list of permissions</param>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemovePermissionsFromProductGroup(string[] permissions, int groupId)
        {
            membershipRepository.RemovePermissionsFromProductGroup(permissions, groupId);
        }

        /// <summary>
        /// Get groups by user
        /// </summary>
        /// <param name="userId">The id of the user</param>
        /// <returns>A list of group</returns>
        public IEnumerable<GroupUser> GetGroupsByUser(int userId)
        {
            return membershipRepository.GetGroupsByUser(userId);
        }

        /// <summary>
        /// Get groups by permission
        /// </summary>
        /// <param name="permission">The permission</param>
        /// <returns>A list of groups</returns>
        public IEnumerable<GroupPermission> GetGroupsByPermission(string permission)
        {
            return membershipRepository.GetGroupsByPermission(permission);
        }

        /// <summary>
        /// Get product groups by permission
        /// </summary>
        /// <param name="permission">The permission</param>
        /// <returns>A list of product groups</returns>
        public IEnumerable<ProductGroupPermission> GetProductGroupsByPermission(string permission)
        {
            return membershipRepository.GetProductGroupsByPermission(permission);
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
            return membershipRepository.GetProductGroupUserByProductAndGroupAndUser(productId, groupId, userId);
        }

        /// <summary>
        /// Remove all permissions from user group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllPermissionsFromGroup(int groupId)
        {
            membershipRepository.RemoveAllPermissionsFromGroup(groupId);
        }

        /// <summary>
        /// Remove all users from user group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllUsersFromGroup(int groupId)
        {
            membershipRepository.RemoveAllUsersFromGroup(groupId);
        }

        /// <summary>
        /// Remove all permissions from product group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllPermissionsFromProductGroup(int groupId)
        {
            membershipRepository.RemoveAllPermissionsFromProductGroup(groupId);
        }

        /// <summary>
        /// Remove all users from product group
        /// </summary>
        /// <param name="groupId">The group id</param>
        /// <returns>void</returns>
        public void RemoveAllUsersFromProductGroup(int groupId)
        {
            membershipRepository.RemoveAllUsersFromProductGroup(groupId);
        }

        /// <summary>
        /// Get product groups by user id
        /// </summary>
        /// <param name="userId">The user id</param>
        /// <returns>A list of product groups</returns>
        public IEnumerable<ProductGroup> GetProductGroupsByUserId(int userId)
        {
            return membershipRepository.GetProductGroupsByUserId(userId);
        }

        /// <summary>
        /// Get the radar local service account for a product.
        /// Creates the account if it doesn't exist.
        /// </summary>
        /// <param name="product">The product</param>
        /// <returns>The service account user object</returns>
        public User GetServiceAccountForProduct(Product product)
        {
            User? serviceAccount = null;
            if (product.ServiceAccountId != null)
            {
                serviceAccount = membershipRepository.GetUser((int)product.ServiceAccountId);
            }
            if (serviceAccount == null)
            {
                // create new user
                serviceAccount = membershipRepository.SaveUser(
                    new User
                    {
                        Username = $"RadarServiceAccount({product.ProductShortName})",
                        CreatedOn = timeProvider.GetUtcNow().UtcDateTime,
                        UpdatedOn = timeProvider.GetUtcNow().UtcDateTime,
                        IsServiceAccount = true,
                        Active = true,
                    }
                );
                // add user to product as service account
                membershipRepository.SetServiceAccount(product.ProductId, serviceAccount.Id);
                // add user to product permission group
                membershipRepository.AddUsersToProduct(new int[] { serviceAccount.Id }, product.ProductId, 1);
            }
            return serviceAccount;
        }

        /// <summary>
        /// Update the last login time for a user
        /// </summary>
        /// <param name="username">The username for which to update the last login</param>
        public void UpdateLastLogin(string username)
        {
            membershipRepository.UpdateLastLogin(username);
        }

        /// <summary>
        /// Check whether removing a user from a product will remove the last admin.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <param name="userIds">The user ids</param>
        /// <returns>True if another admin will exist</returns>
        public bool AdminWillExistAfterRemoval(int productId, IEnumerable<int> userIds)
        {
            return membershipRepository.AdminWillExistAfterRemoval(productId, userIds);
        }

        /// <summary>
        /// Check whether updating a user from a product will remove the last admin.
        /// </summary>
        /// <param name="productId">The product id</param>
        /// <param name="userId">The user ids</param>
        /// <returns>True if another admin will exist</returns>
        public bool AdminWillExistAfterUpdate(int productId, int userId)
        {
            return membershipRepository.AdminWillExistAfterUpdate(productId, userId);
        }
    }
}
