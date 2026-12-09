package com.campusoverflow.identity.application;

import com.campusoverflow.identity.domain.User;
import com.campusoverflow.identity.domain.UserRepository;
import com.campusoverflow.shared.domain.NotFoundException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserQueryService {

    private final UserRepository users;
    private final CourseService courseService;

    public UserQueryService(UserRepository users, CourseService courseService) {
        this.users = users;
        this.courseService = courseService;
    }

    @Transactional(readOnly = true)
    public MeView me(long userId) {
        User u = users.findById(userId).orElseThrow(() -> new NotFoundException("ID-4001", "用户不存在"));
        return new MeView(u.id(), u.username(), u.displayName(), u.email(), u.role(), u.verified(), u.college(),
                u.className(), courseService.myCourses(userId));
    }

    /** @昵称补全：按昵称/学号模糊匹配，空关键词返回空列表，最多 limit 条。 */
    @Transactional(readOnly = true)
    public List<UserHandleView> autocomplete(String keyword, int limit) {
        String q = keyword == null ? "" : keyword.trim();
        if (q.isEmpty()) {
            return List.of();
        }
        int cap = Math.min(Math.max(1, limit), 20);
        return users.findByKeyword(q, cap).stream()
                .map(u -> new UserHandleView(u.id(), u.username(), u.displayName(), u.verified()))
                .toList();
    }
}
