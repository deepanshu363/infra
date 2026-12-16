using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;
using RadarBackend.Models.Output.Membership;

namespace RadarBackend.Services
{
    public interface IMembershipService
    {
        User? GetUser(string username);
        User EnsureUser(string username, string email, string wwid, string costCenter, string businessGroup, string businessUnit);
        GroupCountsDto GetGroups();
        GroupDto? GetGroupById(int groupId);
        GroupDto? GetGroupByName(string name);
        void EditGroup(int groupId, string name, int updatedBy);
        void DeleteGroup(int groupId);
        ProductGroupDto? GetProductGroupById(int groupId);
        ProductGroupDto? GetProductGroupByName(string name);
        void EditProductGroup(int groupId, string name, int updatedBy);
        void DeleteProductGroup(int groupId);
        IEnumerable<UserDto> GetUsers();
        IEnumerable<User> GetLdapUsers(int[] userIds);
        bool AddUsersToGroup(int[] userIds, int groupId, int grantedBy);
        bool RemoveUsersFromGroup(int[] userIds, int groupId);
        void AddPermissionsToGroup(string[] permissions, int groupId, int grantedBy);
        void RemovePermissionsFromGroup(string[] permissions, int groupId);
        IEnumerable<ProductUserDto> GetUsersInProduct(int productId);
        bool AddUsersToProduct(int[] userIds, int productId, int grantedBy);
        bool RemoveUsersFromProduct(int[] userIds, int productId);
        int SaveGroup(Group group);
        int SaveProductGroup(ProductGroup productGroup);
        bool UpdateProductGroupUser(int userId, int productId, int groupId, int grantedBy);
        void AddPermissionsToProductGroup(string[] permissions, int groupId, int grantedBy);
        void RemovePermissionsFromProductGroup(string[] permissions, int groupId);
        IEnumerable<GroupUser> GetGroupsByUser(int userId);
        IEnumerable<GroupPermission> GetGroupsByPermission(string permission);
        IEnumerable<ProductGroupPermission> GetProductGroupsByPermission(string permission);
        ProductGroupUser? GetProductGroupUserByProductAndGroupAndUser(int productId, int groupId, int userId);
        void RemoveAllPermissionsFromGroup(int groupId);
        void RemoveAllUsersFromGroup(int groupId);
        void RemoveAllPermissionsFromProductGroup(int groupId);
        void RemoveAllUsersFromProductGroup(int groupId);
        IEnumerable<ProductGroup> GetProductGroupsByUserId(int userId);
        User GetServiceAccountForProduct(Product productName);
        void UpdateLastLogin(string username);
        bool AdminWillExistAfterRemoval(int productId, IEnumerable<int> userIds);
        bool AdminWillExistAfterUpdate(int productId, int userId);
    }
}
