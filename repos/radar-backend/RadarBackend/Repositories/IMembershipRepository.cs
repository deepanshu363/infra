using RadarBackend.Models.Entities;
using RadarBackend.Models.Local.Membership;

namespace RadarBackend.Repositories
{
    public interface IMembershipRepository
    {
        User SaveUser(User user);
        User? GetUser(string username);
        User? GetUser(int id);
        IEnumerable<FlatProductGroupCount> GetProductGroupCounts();
        IEnumerable<FlatGroupCount> GetGroupCounts();
        FlatGroup? GetGroupById(int groupId);
        FlatGroup? GetGroupByName(string name);
        void EditGroup(int groupId, string name, int updatedBy);
        void DeleteGroup(int groupId);
        FlatProductGroup? GetProductGroupById(int groupId);
        FlatProductGroup? GetProductGroupByName(string name);
        void EditProductGroup(int groupId, string name, int updatedBy);
        void DeleteProductGroup(int groupId);
        IEnumerable<User> GetUsers();
        IEnumerable<User> GetLDAPUsersByIds(int[] userIds);
        bool AddUsersToGroup(int[] userIds, int groupId, int grantedBy);
        bool RemoveUsersFromGroup(int[] userIds, int groupId);
        void AddPermissionsToGroup(string[] permissions, int groupId, int grantedBy);
        void RemovePermissionsFromGroup(string[] permissions, int groupId);
        IEnumerable<FlatProductUser> GetUsersInProduct(int productId);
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
        int GetProductGroupIdByName(string productGroupName);
        User? GetUserByWWID(string wwid);
        User? GetUserByBuildSystemLogin(string buildSystemLogin);
        void UpdateLastLogin(string username);
        void SetServiceAccount(int productID, int serviceAccountId);
        bool AdminWillExistAfterRemoval(int productId, IEnumerable<int> userIds);
        bool AdminWillExistAfterUpdate(int productId, int userId);
    }
}
