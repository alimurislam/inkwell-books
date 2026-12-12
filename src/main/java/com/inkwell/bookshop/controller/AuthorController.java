package com.inkwell.bookshop.controller;

import com.inkwell.bookshop.dto.PartyOption;
import com.inkwell.bookshop.service.AccountService;
import com.inkwell.bookshop.service.BookManagementService;
import com.inkwell.bookshop.service.BookManagementService.Owner;
import com.inkwell.bookshop.service.ProfileService;
import com.inkwell.bookshop.service.SalesService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/** Author pages. All handlers live in {@link BookOwnerController}. */
@Controller
@RequestMapping("/author")
public class AuthorController extends BookOwnerController {

    private final ProfileService profileService;

    public AuthorController(BookManagementService bookManagement, AccountService accountService,
                            ProfileService profileService, SalesService salesService) {
        super(Owner.AUTHOR, "author", "book", "Publisher", bookManagement, accountService, salesService);
        this.profileService = profileService;
    }

    @Override
    protected List<PartyOption> otherParties() {
        return profileService.publisherOptions();
    }
}
